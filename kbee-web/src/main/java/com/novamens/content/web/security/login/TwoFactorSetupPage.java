package com.novamens.content.web.security.login;

import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/** Activation of a mandatory second factor during the login. Clients replace it with the bean "twofactor-setup-page". */
public class TwoFactorSetupPage extends LoginSimplePage {

	private static final long serialVersionUID = 1L;

	public TwoFactorSetupPage() {
		super();
	}

	public TwoFactorSetupPage(PageParameters parameters) {
		super(parameters);
	}

	@Override
	protected Panel newLoginPanel(String id, PageParameters parameters) {
		return new TwoFactorSetupPanel(id);
	}
}
