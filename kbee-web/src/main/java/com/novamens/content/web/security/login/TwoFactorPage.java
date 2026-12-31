package com.novamens.content.web.security.login;

import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/** Second step of the login, with the look of {@link LoginSimplePage}. Clients replace it with the bean "twofactor-page". */
public class TwoFactorPage extends LoginSimplePage {

	private static final long serialVersionUID = 1L;

	public TwoFactorPage() {
		super();
	}

	public TwoFactorPage(PageParameters parameters) {
		super(parameters);
	}

	@Override
	protected Panel newLoginPanel(String id, PageParameters parameters) {
		return new TwoFactorPanel(id);
	}
}
