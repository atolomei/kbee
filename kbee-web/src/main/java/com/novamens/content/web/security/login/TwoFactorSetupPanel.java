package com.novamens.content.web.security.login;

import java.time.OffsetDateTime;
import java.util.Collections;

import javax.servlet.http.HttpServletRequest;

import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.PasswordTextField;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.image.Image;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.flow.RedirectToUrlException;
import org.springframework.security.core.context.SecurityContextHolder;

import com.novamens.beans.BeansService;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.entity.Person;
import com.novamens.content.service.SecurityContentMgmtService;
import com.novamens.content.user.UserProfile;
import com.novamens.kbee.security.KbeeDelegatingPasswordEncoder;
import com.novamens.kbee.security.KbeeUser;
import com.novamens.kbee.security.twofactor.TwoFactorContextRepository;
import com.novamens.kbee.security.twofactor.TwoFactorLogin;
import com.novamens.kbee.security.twofactor.TwoFactorResult;
import com.novamens.kbee.security.twofactor.TwoFactorService;
import com.novamens.kbee.security.twofactor.TwoFactorSetup;
import com.novamens.kbee.security.twofactor.TwoFactorSetup.Step;
import com.novamens.kbee.wicket.services.BrandingWebService;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.email.TwoFactorEmails;
import kbee.util.logging.Logger;

/**
 * Wizard to activate a mandatory second factor: code by email, new password (if somebody else assigned the current one),
 * authenticator app and recovery codes.
 *
 * <p>There is no web session yet. The current step is the one of {@link TwoFactorSetup}, never the one of this
 * component. The last form is plain HTML: it posts to {@link TwoFactorLogin#COMPLETE_URL} (security filter), which opens
 * the session.</p>
 */
public class TwoFactorSetupPanel extends Panel {

	private static final long serialVersionUID = 1L;

	private static final Logger logger = Logger.getLogger(TwoFactorSetupPanel.class.getName());

	private static final int MINIMUM_LENGTH = 8;

	private final IModel<String> code = Model.of("");
	private final IModel<String> password = Model.of("");
	private final IModel<String> passwordCheck = Model.of("");
	/** Key of the message of the last action */
	private String error;

	public TwoFactorSetupPanel(String id) {
		super(id);
	}

	/** Form of one step */
	private abstract class StepForm extends Form<Void> {
		private static final long serialVersionUID = 1L;
		private final Step step;

		private StepForm(String id, Step step) {
			super(id);
			this.step = step;
		}

		@Override
		protected void onConfigure() {
			super.onConfigure();
			setVisible(setup().getStep() == step);
		}

		@Override
		protected final void onSubmit() {
			error = null;
			TwoFactorSetup setup = setup();
			if (setup.getStep() == step) // or an old page of the browser: it shows the current step
				error = submit(setup);
			code.setObject("");
			password.setObject("");
			passwordCheck.setObject("");
		}

		/** @return the key of the error, or null */
		protected abstract String submit(TwoFactorSetup setup);
	}

	@Override
	protected void onInitialize() {
		super.onInitialize();

		add(newLogo("logo"));
		add(new Label("step-title", () -> text("title." + setup().getStep())));

		WebMarkupContainer errorContainer = new WebMarkupContainer("error-container") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(error != null);
			}
		};
		errorContainer.add(new Label("error", () -> error == null ? "" : text(error)));
		add(errorContainer);

		addEmailStep();
		addPasswordStep();
		addAppStep();

		WebMarkupContainer codes = new WebMarkupContainer("codes-step") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(setup().getStep() == Step.CODES);
			}
		};
		codes.add(new Label("codes", () -> String.join("\n", setup().getRecoveryCodes())));
		add(codes);
	}

	private void addEmailStep() {
		WebMarkupContainer noEmail = new WebMarkupContainer("no-email") {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(setup().getStep() == Step.EMAIL && !hasEmail());
			}
		};
		add(noEmail);

		Form<Void> send = new StepForm("email-send", Step.EMAIL) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(isVisible() && hasEmail());
			}
			@Override
			protected String submit(TwoFactorSetup setup) {
				return sendCode(setup);
			}
		};
		send.add(new Label("email", () -> text(setup().isEmailSent() ? "email.sent" : "email.instructions") + " " + mask(person().getEmail())));
		send.add(new Label("send", () -> text(setup().isEmailSent() ? "email.resend" : "email.send")));
		add(send);

		Form<Void> verify = new StepForm("email-verify", Step.EMAIL) {
			private static final long serialVersionUID = 1L;
			@Override
			protected void onConfigure() {
				super.onConfigure();
				setVisible(isVisible() && setup().isEmailSent());
			}
			@Override
			protected String submit(TwoFactorSetup setup) {
				TwoFactorResult result = setup.verifyEmailCode(code.getObject());
				return result == TwoFactorResult.OK ? null : result == TwoFactorResult.INVALID ? "email.invalid" : "email.expired";
			}
		};
		verify.add(new TextField<>("code", code));
		add(verify);
	}

	private String sendCode(TwoFactorSetup setup) {
		Person person = person();
		if (!hasEmail())
			return null; // the page explains it
		String value = setup.createEmailCode();
		if (value == null)
			return "email.wait";
		TwoFactorEmails.sendCode(person, user().getLocale(), value, TwoFactorService.EMAIL_CODE_TIME.toMinutes());
		setup.setEmailSent();
		return null;
	}

	private void addPasswordStep() {
		Form<Void> form = new StepForm("password-step", Step.PASSWORD) {
			private static final long serialVersionUID = 1L;
			@Override
			protected String submit(TwoFactorSetup setup) {
				return changePassword(setup);
			}
		};
		form.add(new PasswordTextField("password", password).setRequired(false));
		form.add(new PasswordTextField("password-check", passwordCheck).setRequired(false));
		add(form);
	}

	private String changePassword(TwoFactorSetup setup) {
		String value = password.getObject();
		KbeeUser user = user();
		String invalid = checkPassword(value, passwordCheck.getObject());
		if (invalid != null)
			return invalid;
		if (new KbeeDelegatingPasswordEncoder().matches(value, user.getPassword()))
			return "password.same";

		SecurityService security = ServiceLocator.getService(SecurityService.class);
		// authenticated only to save the change: it must not open a web session
		TwoFactorContextRepository.beforeAuthentication(setup.getUserId(), request());
		try {
			security.authenticate(user.getName());
			// only one user instance per session: the one in the user profile
			user = (KbeeUser) contentDao().findUserProfileByUser(user).getUser();
			user.setOwnPassword(value);
			user.setPasswordLastModifiedDate(OffsetDateTime.now());
			ServiceLocator.getService(SecurityContentMgmtService.class).update(user, Collections.singletonList("Password Reset"));
			setup.setPasswordChanged();
			return null;
		}
		catch (Exception e) {
			logger.error(e);
			return "password.error";
		}
		finally {
			SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
		}
	}

	/** The rules of the password recovery */
	static String checkPassword(String value, String check) {
		if (value == null || value.length() < MINIMUM_LENGTH)
			return "password.length";
		if (!value.matches(".*[0-9].*"))
			return "password.digit";
		if (!value.matches(".*[A-Z].*"))
			return "password.capital";
		return value.equals(check) ? null : "password.different";
	}

	private void addAppStep() {
		Form<Void> form = new StepForm("app-step", Step.APP) {
			private static final long serialVersionUID = 1L;
			@Override
			protected String submit(TwoFactorSetup setup) {
				if (!setup.confirm(code.getObject()))
					return "app.invalid";
				logger.info("Two factor authentication activated during the login: " + user().getName());
				try {
					TwoFactorEmails.sendActivated(person(), user().getLocale());
				}
				catch (Exception e) {
					logger.error(e); // it is already active: the user has to see the recovery codes
				}
				return null;
			}
		};
		form.add(new Label("qr", () -> TwoFactorQr.svg(user().getName(), secret())).setEscapeModelStrings(false));
		form.add(new Label("secret", () -> TwoFactorQr.readable(secret())));
		form.add(new TextField<>("code", code));
		add(form);
	}

	private String secret() {
		try {
			return setup().getSecret();
		}
		catch (IllegalStateException e) {
			// activated meanwhile in another session: that login asks for the code
			logger.error(e);
			throw new RedirectToUrlException("/login");
		}
	}

	private static HttpServletRequest request() {
		return (HttpServletRequest) RequestCycle.get().getRequest().getContainerRequest();
	}

	private static TwoFactorSetup setup() {
		TwoFactorSetup setup = TwoFactorLogin.getSetup(request());
		if (setup == null)
			throw new RedirectToUrlException("/login");
		return setup;
	}

	private static ContentDao contentDao() {
		return (ContentDao) ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}

	private static KbeeUser user() {
		return (KbeeUser) ServiceLocator.getService(SecurityService.class).findUserById(setup().getUserId());
	}

	private static Person person() {
		UserProfile profile = contentDao().findUserProfileByUser(user());
		return profile != null ? profile.getPerson() : null;
	}

	private static boolean hasEmail() {
		Person person = person();
		return person != null && person.getEmail() != null && person.getEmail().indexOf('@') > 0;
	}

	/** The user recognizes the address; somebody who only has the password does not learn it */
	static String mask(String email) {
		return email.charAt(0) + "\u2022\u2022\u2022\u2022\u2022" + email.substring(email.lastIndexOf('@'));
	}

	private String text(String key) {
		return new StringResourceModel(key, this, null).getString();
	}

	protected Image newLogo(String id) {
		return new Image(id, ServiceLocator.getService(BrandingWebService.class).getLoginLogo());
	}
}
