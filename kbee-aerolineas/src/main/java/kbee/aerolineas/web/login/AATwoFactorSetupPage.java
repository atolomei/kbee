package kbee.aerolineas.web.login;

import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/** Activation of the mandatory second factor. Mounted dynamically as bean "twofactor-setup-page". */
public class AATwoFactorSetupPage extends AALoginPage {

	private static final long serialVersionUID = 1L;

	public AATwoFactorSetupPage() {
		super();
	}

	public AATwoFactorSetupPage(PageParameters parameters) {
		super(parameters);
	}

	@Override
	protected Panel newLoginPanel(String id, PageParameters parameters) {
		return new AATwoFactorSetupPanel(id);
	}
}
