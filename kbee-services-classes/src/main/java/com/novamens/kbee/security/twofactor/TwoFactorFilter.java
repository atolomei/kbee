package com.novamens.kbee.security.twofactor;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.novamens.kbee.security.KbeeUserDetail;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Second step of the web login, see {@link TwoFactorLogin}.
 *
 * <p>It also closes the way around the login form: the web pages do not accept an Authorization header (Basic or
 * Bearer) of a user with second factor. The REST API (/api) still accepts it, but
 * that authentication is not kept in the HTTP session ({@link TwoFactorContextRepository}).</p>
 */
public class TwoFactorFilter extends OncePerRequestFilter {

	private TwoFactorLogin login;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if ("POST".equals(request.getMethod()) && TwoFactorLogin.CHECK_URL.equals(request.getServletPath())) {
			login.verify(request, response);
			return;
		}
		if ("POST".equals(request.getMethod()) && TwoFactorLogin.COMPLETE_URL.equals(request.getServletPath())) {
			login.completeSetup(request, response);
			return;
		}
		if (request.getHeader("Authorization") != null && hasSecondFactor()) {
			TwoFactorContextRepository.doNotSave(request);
			if (!isApi(request)) {
				SecurityContextHolder.clearContext();
				response.sendError(HttpServletResponse.SC_FORBIDDEN);
				return;
			}
		}
		chain.doFilter(request, response);
	}

	private static boolean isApi(HttpServletRequest request) {
		String path = request.getServletPath();
		return path.equals("/api") || path.startsWith("/api/");
	}

	private static boolean hasSecondFactor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated())
			return false;
		if (authentication.getPrincipal() instanceof KbeeUserDetail)
			return TwoFactorService.get().isProtected(Long.valueOf(((KbeeUserDetail) authentication.getPrincipal()).getId().toString()));
		return TwoFactorService.get().isProtected(authentication.getName());
	}

	public void setLogin(TwoFactorLogin login) {
		this.login = login;
	}
}
