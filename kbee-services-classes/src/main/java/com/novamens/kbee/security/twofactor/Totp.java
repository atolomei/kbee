package com.novamens.kbee.security.twofactor;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.codec.binary.Base32;

/**
 * Time based one time passwords (RFC 6238) with the parameters every authenticator app supports: HMAC-SHA1, 6 digits,
 * 30 seconds.
 */
public final class Totp {

	public static final int DIGITS = 6;
	public static final int PERIOD_SECONDS = 30;

	/** Periods accepted before and after the current one (clock differences) */
	private static final int WINDOW = 1;
	private static final int SECRET_BYTES = 20;
	private static final int MODULUS = 1_000_000;

	private static final SecureRandom RANDOM = new SecureRandom();

	private Totp() {
	}

	/** @return new secret, in Base32 without padding */
	public static String newSecret() {
		byte[] secret = new byte[SECRET_BYTES];
		RANDOM.nextBytes(secret);
		return new Base32().encodeToString(secret).replace("=", "");
	}

	/**
	 * @param lastCounter period of the last accepted code: that code and the previous ones are rejected
	 * @return the period of the code, or -1 if the code is not valid
	 */
	public static long verify(String secret, String code, long epochSeconds, long lastCounter) {
		long current = epochSeconds / PERIOD_SECONDS;
		long found = -1;
		for (long counter = current - WINDOW; counter <= current + WINDOW; counter++) {
			boolean match = MessageDigest.isEqual(code(secret, counter).getBytes(StandardCharsets.US_ASCII),
					code.getBytes(StandardCharsets.UTF_8));
			if (match && counter > lastCounter && found < 0)
				found = counter;
		}
		return found;
	}

	public static String code(String secret, long counter) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(new Base32().decode(secret), "HmacSHA1"));
			byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
			int offset = hash[hash.length - 1] & 0x0f;
			int value = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & 0x7fffffff;
			return String.format("%0" + DIGITS + "d", value % MODULUS);
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("Cannot calculate the TOTP code", e);
		}
	}

	/** @return otpauth URI for the QR code */
	public static String uri(String issuer, String account, String secret) {
		return "otpauth://totp/" + encode(issuer) + ":" + encode(account) + "?secret=" + secret + "&issuer="
				+ encode(issuer) + "&algorithm=SHA1&digits=" + DIGITS + "&period=" + PERIOD_SECONDS;
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
	}
}
