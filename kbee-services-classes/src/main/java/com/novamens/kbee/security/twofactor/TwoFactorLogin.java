package com.novamens.kbee.security.twofactor;

import java.io.IOException;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import com.novamens.kbee.security.KbeeUserDetail;
import com.novamens.kbee.security.KbeeWebAuthenticationDetails;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Success handler of the login form (any login page: all of them post to /j_spring_security_check). If the user has a
 * second factor, the session is left without authentication until {@link TwoFactorFilter} verifies the code. If it is
 * mandatory and the user has not activated it, until the activation is complete ({@link TwoFactorSetup}).
 *
 * <p>The second factor is the one of the owner of the password ({@link KbeeUserDetail#getId()}): in the "su" logins
 * that is root, not the user whose session is opened.</p>
 */
public class TwoFactorLogin extends SavedRequestAwareAuthenticationSuccessHandler implements ApplicationEventPublisherAware {

	public static final String PAGE_URL = "/twofactor";
	public static final String CHECK_URL = "/twofactor/check";
	public static final String SETUP_URL = "/twofactor/setup";
	public static final String COMPLETE_URL = "/twofactor/complete";
	public static final Duration PENDING_TIME = Duration.ofMinutes(5);

	private static final String PENDING = TwoFactorLogin.class.getName() + ".PENDING";
	private static final String COMPLETED = TwoFactorLogin.class.getName() + ".COMPLETED";
	private static final Logger log = LogManager.getLogger(TwoFactorLogin.class);

	/** Login with the right password that waits for the code */
	private static class Pending implements Serializable {
		private static final long serialVersionUID = 1L;
		private final Authentication authentication;
		private final Long ownerId;
		private final Instant expires;
		/** Only if the second factor has to be activated */
		private final TwoFactorSetup setup;

		private Pending(Authentication authentication, Long ownerId, Instant expires, TwoFactorSetup setup) {
			this.authentication = authentication;
			this.ownerId = ownerId;
			this.expires = expires;
			this.setup = setup;
		}

		private boolean isExpired() {
			return setup != null ? setup.isExpired() : !expires.isAfter(Instant.now());
		}
	}

	private SessionRegistry sessionRegistry;
	private ApplicationEventPublisher events;

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
			throws IOException, ServletException {
		boolean required = true; // if the query fails the session must not stay authenticated
		try {
			required = isRequired(authentication);
		}
		finally {
			if (required)
				removeAuthentication(request);
		}
		if (!required) {
			super.onAuthenticationSuccess(request, response, authentication);
			return;
		}
		if (authentication instanceof AbstractAuthenticationToken)
			((AbstractAuthenticationToken) authentication).setDetails(null); // they hold this request
		Long ownerId = ownerId(authentication);
		TwoFactorService service = TwoFactorService.get();
		TwoFactorSetup setup = service.isEnabled(ownerId) ? null
				: new TwoFactorSetup(ownerId, service.isPasswordChangeRequired(ownerId));
		request.getSession().setAttribute(PENDING,
				new Pending(authentication, ownerId, Instant.now().plus(PENDING_TIME), setup));
		getRedirectStrategy().sendRedirect(request, response, setup != null ? SETUP_URL : PAGE_URL);
	}

	/** Second step: the code sent by the page */
	void verify(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		Pending pending = pending(request);
		if (pending == null) {
			restart(request, response);
			return;
		}
		if (pending.setup != null) {
			getRedirectStrategy().sendRedirect(request, response, SETUP_URL);
			return;
		}
		switch (TwoFactorService.get().verify(pending.ownerId, request.getParameter("code"))) {
			case OK:
				complete(request, response, pending.authentication);
				break;
			case INVALID:
				log.warn("Wrong second factor: " + pending.authentication.getName() + " from " + request.getRemoteAddr());
				getRedirectStrategy().sendRedirect(request, response, PAGE_URL + "?error=1");
				break;
			case LOCKED:
				log.warn("Second factor locked: " + pending.authentication.getName() + " from " + request.getRemoteAddr());
				getRedirectStrategy().sendRedirect(request, response, PAGE_URL + "?error=2");
				break;
			default: // NOT_ENABLED: an administrator removed it meanwhile
				restart(request, response);
		}
	}

	/** The user finished the activation: opens the session */
	void completeSetup(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		Pending pending = pending(request);
		if (pending == null || pending.setup == null) {
			restart(request, response);
			return;
		}
		if (pending.setup.getStep() != TwoFactorSetup.Step.CODES) {
			getRedirectStrategy().sendRedirect(request, response, SETUP_URL);
			return;
		}
		complete(request, response, pending.authentication);
	}

	private void complete(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
			throws IOException, ServletException {
		HttpSession session = request.getSession();
		session.removeAttribute(PENDING);
		request.changeSessionId();
		if (authentication instanceof AbstractAuthenticationToken)
			((AbstractAuthenticationToken) authentication).setDetails(new KbeeWebAuthenticationDetails(request));

		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
		if (sessionRegistry != null)
			sessionRegistry.registerNewSession(session.getId(), authentication.getPrincipal());

		// the login is recorded now (see isWaiting)
		request.setAttribute(COMPLETED, Boolean.TRUE);
		events.publishEvent(new AuthenticationSuccessEvent(authentication));
		super.onAuthenticationSuccess(request, response, authentication);
	}

	private void removeAuthentication(HttpServletRequest request) {
		SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
		HttpSession session = request.getSession(false);
		if (session == null)
			return;
		session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
		if (sessionRegistry != null)
			sessionRegistry.removeSessionInformation(session.getId());
	}

	private void restart(HttpServletRequest request, HttpServletResponse response) throws IOException {
		HttpSession session = request.getSession(false);
		if (session != null)
			session.removeAttribute(PENDING);
		getRedirectStrategy().sendRedirect(request, response, "/login?login_error=1");
	}

	private static Pending pending(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		Pending pending = session != null ? (Pending) session.getAttribute(PENDING) : null;
		return pending != null && !pending.isExpired() ? pending : null;
	}

	/** @return true if this session has a login that waits for the code */
	public static boolean isPending(HttpServletRequest request) {
		Pending pending = pending(request);
		return pending != null && pending.setup == null;
	}

	/** @return the activation in progress in this session, or null */
	public static TwoFactorSetup getSetup(HttpServletRequest request) {
		Pending pending = pending(request);
		return pending != null ? pending.setup : null;
	}

	/** @return true if the password is right but the login is not complete: it must not be recorded as a login yet */
	public static boolean isWaiting(HttpServletRequest request, Authentication authentication) {
		return request.getAttribute(COMPLETED) == null && isRequired(authentication);
	}

	private static boolean isRequired(Authentication authentication) {
		return TwoFactorService.get().isProtected(ownerId(authentication));
	}

	private static Long ownerId(Authentication authentication) {
		return Long.valueOf(((KbeeUserDetail) authentication.getPrincipal()).getId().toString());
	}

	public void setSessionRegistry(SessionRegistry sessionRegistry) {
		this.sessionRegistry = sessionRegistry;
	}

	@Override
	public void setApplicationEventPublisher(ApplicationEventPublisher events) {
		this.events = events;
	}
}
