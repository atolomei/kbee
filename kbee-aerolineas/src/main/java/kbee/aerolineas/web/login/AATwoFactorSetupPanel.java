package kbee.aerolineas.web.login;

import org.apache.wicket.markup.html.image.Image;
import org.apache.wicket.request.resource.PackageResourceReference;

import com.novamens.content.web.security.login.TwoFactorSetupPanel;

/** {@link TwoFactorSetupPanel} with the markup of {@link AALoginPanel}; the texts are inherited */
public class AATwoFactorSetupPanel extends TwoFactorSetupPanel {

	private static final long serialVersionUID = 1L;

	public AATwoFactorSetupPanel(String id) {
		super(id);
	}

	@Override
	protected Image newLogo(String id) {
		return new Image(id, new PackageResourceReference(AALoginPanel.class, "aa-logo.png"));
	}
}
