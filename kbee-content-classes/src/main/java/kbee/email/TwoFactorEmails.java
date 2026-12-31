package kbee.email;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import org.springframework.web.util.HtmlUtils;

import com.novamens.content.entity.Person;
import com.novamens.email.EmailData;
import com.novamens.email.EmailService;
import com.novamens.service.BrandingService;
import com.novamens.service.ServiceLocator;

import kbee.util.PropertiesFactory;

/**
 * Emails of the activation of the second factor. They do not use the templates of the domain: if one of them is missing
 * or wrong, the users could not log in.
 */
public final class TwoFactorEmails {

	/**
	 * Only for development: "true" also writes the code to the console, for servers that cannot send emails. Anyone who
	 * reads the console can then pass the verification of the email.
	 */
	static final String CONSOLE_PROPERTY = "twofactor.email.console";

	private TwoFactorEmails() {
	}

	/** Code that proves access to the email */
	public static void sendCode(Person person, Locale locale, String code, long minutes) {
		if (isConsole())
			System.out.println("[" + CONSOLE_PROPERTY + "] Two factor email code for " + person.getEmail() + ": " + code);
		send(person, locale, "code", code, String.valueOf(minutes));
	}

	/** Notice: the second factor was activated */
	public static void sendActivated(Person person, Locale locale) {
		send(person, locale, "activated");
	}

	private static boolean isConsole() {
		return "true".equalsIgnoreCase(PropertiesFactory.getInstance("kbee").getProperties().getProperty(CONSOLE_PROPERTY, "false").trim());
	}

	private static void send(Person person, Locale locale, String key, String... values) {
		EmailService service = ServiceLocator.getService(EmailService.class);
		String application = ServiceLocator.getService(BrandingService.class).getApplicationShortName();
		String name = person.getFirstLastName();
		Object[] parameters = new Object[values.length + 2];
		parameters[0] = HtmlUtils.htmlEscape(name == null ? "" : name);
		parameters[1] = HtmlUtils.htmlEscape(application == null ? "" : application);
		System.arraycopy(values, 0, parameters, 2, values.length);
		service.sendEmail(person, new EmailData(service.getNoReplyEmailAddress(), person.getEmail(),
				text(locale, key + ".subject", "", application == null ? "" : application), text(locale, key + ".body", parameters),
				"two-factor-" + key));
	}

	static String text(Locale locale, String key, Object... parameters) {
		// without the fallback to the locale of the server
		ResourceBundle bundle = ResourceBundle.getBundle(TwoFactorEmails.class.getName(), locale,
				ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
		return new MessageFormat(bundle.getString(key), locale).format(parameters);
	}
}
