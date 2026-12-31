package com.novamens.kbee.security.twofactor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SaveContextOnUpdateOrErrorResponseWrapper;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Spring Security 5 saves in the HTTP session any authentication made during a request, whatever its origin: the API
 * (Basic, /api/auth/login) or the password recovery would open a web session without the second factor. For the users
 * that have it, that authentication lasts only for the request.
 */
public class TwoFactorContextRepository extends HttpSessionSecurityContextRepository {

	private static final String RESPONSE = TwoFactorContextRepository.class.getName() + ".RESPONSE";
	private static final String DO_NOT_SAVE = TwoFactorContextRepository.class.getName() + ".DO_NOT_SAVE";

	@Override
	public SecurityContext loadContext(HttpRequestResponseHolder holder) {
		HttpServletRequest request = holder.getRequest();
		SecurityContext context = super.loadContext(holder);
		request.setAttribute(RESPONSE, holder.getResponse());
		return context;
	}

	@Override
	public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
		if (request.getAttribute(DO_NOT_SAVE) == null)
			super.saveContext(context, request, response);
	}

	/** The session keeps the authentication it had before this request */
	static void doNotSave(HttpServletRequest request) {
		request.setAttribute(DO_NOT_SAVE, Boolean.TRUE);
		Object response = request.getAttribute(RESPONSE);
		if (response instanceof SaveContextOnUpdateOrErrorResponseWrapper) // it also saves when the response is committed
			((SaveContextOnUpdateOrErrorResponseWrapper) response).disableSaveOnResponseCommitted();
	}

	/**
	 * To be called before authenticating a user in the current request by other means than the login form. If the user
	 * has a second factor (or must activate it), that authentication will not reach the session.
	 */
	public static void beforeAuthentication(Long userId, HttpServletRequest request) {
		if (!TwoFactorService.get().isProtected(userId))
			return;
		if (request != null)
			doNotSave(request);
		// the current context can be the object stored in the session: it must not be changed
		SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
	}

	/** The same, in the request of a Spring MVC controller */
	public static void beforeAuthentication(Long userId) {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		beforeAuthentication(userId,
				attributes instanceof ServletRequestAttributes ? ((ServletRequestAttributes) attributes).getRequest() : null);
	}
}
