package kbee.web.security.user;

import java.util.List;

import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.StringResourceModel;

import com.novamens.content.user.UserProfile;
import com.novamens.content.web.security.login.TwoFactorQr;
import com.novamens.kbee.security.twofactor.TwoFactorResult;
import com.novamens.kbee.security.twofactor.TwoFactorService;
import com.novamens.security.User;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.util.logging.Logger;

/**
 * Second factor of the web login. The users turn it on and off in their own account; a security administrator can
 * only remove it (lost device).
 */
public class UserTwoFactorEditor extends Panel {

	private static final long serialVersionUID = 1L;

	private static final Logger logger = Logger.getLogger(UserTwoFactorEditor.class.getName());

	private final Long userId;
	private final String username;
	private final boolean own;
	private final boolean canReset;

	private final IModel<String> code = Model.of("");
	private final IModel<String> message = Model.of("");

	/** Enrollment in progress */
	private String secret;
	/** Shown only once, when they are created */
	private List<String> recoveryCodes;

	public UserTwoFactorEditor(String id, IModel<UserProfile> model, boolean securityAdmin) {
		super(id, model);
		SecurityService security = ServiceLocator.getService(SecurityService.class);
		User user = model.getObject().getUser();
		User sessionUser = security.getSessionUser();
		this.userId = Long.valueOf(user.getId().toString());
		this.username = user.getName();
		this.own = sessionUser != null && sessionUser.getId().toString().equals(userId.toString());
		// only root can change a root user
		this.canReset = !own && securityAdmin
				&& (!username.startsWith("root@") || sessionUser.getName().startsWith("root@"));
		setOutputMarkupId(true);
	}

	@Override
	protected void onInitialize() {
		super.onInitialize();

		add(new Label("status", () -> text(enabled() ? "status.enabled" : "status.disabled")
				+ (required() ? " " + text("status.required") : "")));
		add(new Label("message", message) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(!message.getObject().isEmpty());
			}
		});

		WebMarkupContainer codes = new WebMarkupContainer("recovery") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(recoveryCodes != null);
			}
		};
		codes.add(new Label("codes", () -> recoveryCodes == null ? "" : String.join("\n", recoveryCodes)));
		add(codes);

		add(new AjaxLink<Void>("begin") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(own && secret == null && !enabled());
			}
			@Override
			public void onClick(AjaxRequestTarget target) {
				clear();
				secret = TwoFactorService.get().beginEnrollment(userId);
				target.add(UserTwoFactorEditor.this);
			}
		});

		add(enrollmentForm());
		add(enabledForm());

		add(new AjaxLink<Void>("reset") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(canReset && enabled());
			}
			@Override
			public void onClick(AjaxRequestTarget target) {
				clear();
				TwoFactorService.get().reset(userId);
				logger.info("Two factor authentication of " + username + " removed by "
						+ ServiceLocator.getService(SecurityService.class).getSessionUser().getName());
				target.add(UserTwoFactorEditor.this);
			}
		});
	}

	private Form<Void> enrollmentForm() {
		Form<Void> form = new Form<>("enrollment") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(own && secret != null);
			}
		};
		form.add(new Label("qr", () -> secret == null ? "" : TwoFactorQr.svg(username, secret)).setEscapeModelStrings(false));
		form.add(new Label("secret", () -> secret == null ? "" : TwoFactorQr.readable(secret)));
		form.add(new TextField<>("code", code));
		form.add(new AjaxButton("confirm", form) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onSubmit(AjaxRequestTarget target) {
				List<String> created = TwoFactorService.get().confirmEnrollment(userId, code.getObject());
				code.setObject("");
				if (created != null) {
					clear();
					recoveryCodes = created;
				}
				else {
					message.setObject(text("invalid"));
				}
				target.add(UserTwoFactorEditor.this);
			}
		});
		return form;
	}

	private Form<Void> enabledForm() {
		Form<Void> form = new Form<>("enabled") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(own && enabled());
			}
		};
		form.add(new Label("remaining", () -> text("remaining") + " " + TwoFactorService.get().getRemainingRecoveryCodes(userId)));
		form.add(new TextField<>("code", code));
		form.add(new AjaxButton("renew", form) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onSubmit(AjaxRequestTarget target) {
				List<String> created = TwoFactorService.get().renewRecoveryCodes(userId, code.getObject());
				clear();
				recoveryCodes = created;
				if (created == null)
					message.setObject(text("invalid"));
				target.add(UserTwoFactorEditor.this);
			}
		});
		form.add(new AjaxButton("disable", form) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(!required());
			}
			@Override
			protected void onSubmit(AjaxRequestTarget target) {
				TwoFactorResult result = TwoFactorService.get().disable(userId, code.getObject());
				clear();
				if (result == TwoFactorResult.LOCKED)
					message.setObject(text("locked"));
				else if (result == TwoFactorResult.REQUIRED)
					message.setObject(text("status.required"));
				else if (result == TwoFactorResult.INVALID)
					message.setObject(text("invalid"));
				target.add(UserTwoFactorEditor.this);
			}
		});
		return form;
	}

	private void clear() {
		secret = null;
		recoveryCodes = null;
		code.setObject("");
		message.setObject("");
	}

	private boolean enabled() {
		return TwoFactorService.get().isEnabled(userId);
	}

	private boolean required() {
		return TwoFactorService.get().isRequired(userId);
	}

	private String text(String key) {
		return new StringResourceModel(key, this, null).getString();
	}
}
