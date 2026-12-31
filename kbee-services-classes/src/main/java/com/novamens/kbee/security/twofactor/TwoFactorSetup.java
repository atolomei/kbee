package com.novamens.kbee.security.twofactor;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Activation of a mandatory second factor during the login: the password is right, but there is no web session until the
 * last step. It lives in the HTTP session ({@link TwoFactorLogin#getSetup}); the steps can only be done in order.
 */
public class TwoFactorSetup implements Serializable {

	private static final long serialVersionUID = 1L;

	/** To complete each step */
	public static final Duration STEP_TIME = Duration.ofMinutes(15);

	public enum Step {
		/** Prove access to the registered email */
		EMAIL,
		/** Replace the password assigned by somebody else */
		PASSWORD,
		/** Link the authenticator app */
		APP,
		/** Save the recovery codes */
		CODES
	}

	private final Long userId;
	private boolean emailSent;
	private boolean emailVerified;
	private boolean passwordChangeRequired;
	private String secret;
	private List<String> recoveryCodes;
	private Instant expires;

	public TwoFactorSetup(Long userId, boolean passwordChangeRequired) {
		this.userId = userId;
		this.passwordChangeRequired = passwordChangeRequired;
		renew();
	}

	public Long getUserId() {
		return userId;
	}

	public Step getStep() {
		if (!emailVerified)
			return Step.EMAIL;
		if (passwordChangeRequired)
			return Step.PASSWORD;
		return recoveryCodes == null ? Step.APP : Step.CODES;
	}

	/** @return the code to send, or null if the user has to wait (see {@link TwoFactorService#createEmailCode}) */
	public String createEmailCode() {
		check(Step.EMAIL);
		return service().createEmailCode(userId);
	}

	/** The email with the code was sent */
	public void setEmailSent() {
		emailSent = true;
	}

	public boolean isEmailSent() {
		return emailSent;
	}

	public TwoFactorResult verifyEmailCode(String code) {
		check(Step.EMAIL);
		TwoFactorResult result = service().verifyEmailCode(userId, code);
		if (result == TwoFactorResult.OK) {
			emailVerified = true;
			renew();
		}
		return result;
	}

	/** The user chose a new password */
	public void setPasswordChanged() {
		check(Step.PASSWORD);
		passwordChangeRequired = false;
		renew();
	}

	/** Secret for the authenticator app: the same one until it is confirmed */
	public String getSecret() {
		check(Step.APP);
		if (secret == null)
			secret = service().beginEnrollment(userId);
		return secret;
	}

	/** @return false if the code is not valid */
	public boolean confirm(String code) {
		check(Step.APP);
		List<String> codes = service().confirmEnrollment(userId, code);
		if (codes == null)
			return false;
		recoveryCodes = codes;
		secret = null;
		renew();
		return true;
	}

	public List<String> getRecoveryCodes() {
		check(Step.CODES);
		return recoveryCodes;
	}

	boolean isExpired() {
		return !expires.isAfter(Instant.now());
	}

	private void renew() {
		expires = Instant.now().plus(STEP_TIME);
	}

	private void check(Step step) {
		if (getStep() != step)
			throw new IllegalStateException("Two factor setup of user " + userId + ": expected " + step + ", it is " + getStep());
	}

	protected TwoFactorService service() {
		return TwoFactorService.get();
	}
}
