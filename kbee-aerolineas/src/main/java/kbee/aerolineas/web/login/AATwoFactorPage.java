package kbee.aerolineas.web.login;

import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.request.mapper.parameter.PageParameters;

/** Second step of the login. Mounted dynamically as bean "twofactor-page". */
public class AATwoFactorPage extends AALoginPage {

	private static final long serialVersionUID = 1L;

	public AATwoFactorPage() {
		super();
	}

	public AATwoFactorPage(PageParameters parameters) {
		super(parameters);
	}

	@Override
	protected Panel newLoginPanel(String id, PageParameters parameters) {
		return new AATwoFactorPanel(id);
	}
}
