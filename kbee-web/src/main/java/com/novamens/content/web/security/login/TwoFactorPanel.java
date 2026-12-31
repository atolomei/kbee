package com.novamens.content.web.security.login;

import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.image.Image;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.flow.RedirectToUrlException;
import org.apache.wicket.request.http.WebRequest;

import com.novamens.kbee.security.twofactor.TwoFactorLogin;
import com.novamens.kbee.wicket.services.BrandingWebService;
import com.novamens.service.ServiceLocator;

import javax.servlet.http.HttpServletRequest;

/**
 * Second step of the login: asks for the code. The form is plain HTML, it posts to {@link TwoFactorLogin#CHECK_URL}
 * (security filter), like the login form does with /j_spring_security_check.
 */
public class TwoFactorPanel extends Panel {

	private static final long serialVersionUID = 1L;

	public TwoFactorPanel(String id) {
		super(id);
	}

	@Override
	protected void onInitialize() {
		super.onInitialize();

		WebRequest request = (WebRequest) RequestCycle.get().getRequest();
		if (!TwoFactorLogin.isPending((HttpServletRequest) request.getContainerRequest()))
			throw new RedirectToUrlException("/login");

		add(newLogo("logo"));

		String error = request.getQueryParameters().getParameterValue("error").toString("");
		WebMarkupContainer errorContainer = new WebMarkupContainer("error-container");
		errorContainer.setVisible(!error.isEmpty());
		errorContainer.add(new Label("error", new StringResourceModel("2".equals(error) ? "locked" : "invalid", this, null)));
		add(errorContainer);
	}

	protected Image newLogo(String id) {
		return new Image(id, ServiceLocator.getService(BrandingWebService.class).getLoginLogo());
	}
}
