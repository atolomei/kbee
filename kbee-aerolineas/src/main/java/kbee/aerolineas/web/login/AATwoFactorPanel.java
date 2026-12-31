package kbee.aerolineas.web.login;

import org.apache.wicket.markup.html.image.Image;
import org.apache.wicket.request.resource.PackageResourceReference;

import com.novamens.content.web.security.login.TwoFactorPanel;

/** {@link TwoFactorPanel} with the markup of {@link AALoginPanel}; the texts are inherited */
public class AATwoFactorPanel extends TwoFactorPanel {

	private static final long serialVersionUID = 1L;

	public AATwoFactorPanel(String id) {
		super(id);
	}

	@Override
	protected Image newLogo(String id) {
		return new Image(id, new PackageResourceReference(AALoginPanel.class, "aa-logo.png"));
	}
}
