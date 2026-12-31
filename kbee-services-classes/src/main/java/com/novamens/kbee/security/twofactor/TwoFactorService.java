package com.novamens.kbee.security.twofactor;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import javax.sql.DataSource;

import org.apache.commons.codec.binary.Base32;
import org.apache.commons.codec.binary.Hex;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.novamens.beans.BeansService;
import com.novamens.encryption.EncryptionSystemService;
import com.novamens.service.ServiceLocator;

/**
 * Second factor of the web login: codes of an authenticator app ({@link Totp}) and single use recovery codes. Each
 * user decides whether to use it.
 *
 * <p>Tables user_two_factor and user_two_factor_code (db-evolution v9.0.xml). It works with JDBC and its own
 * transactions: the failed attempts have to be kept even if the caller rolls back, and the login filters run without
 * a Hibernate session.</p>
 *
 * <p>An administrator can make it mandatory for an account (users.two_factor_required): then the user activates it
 * during the login ({@link TwoFactorSetup}), after proving access to the registered email.</p>
 */
public class TwoFactorService {

	public static final String BEAN = "twoFactorService";

	public static final int MAX_FAILED_ATTEMPTS = 5;
	public static final Duration LOCK_TIME = Duration.ofMinutes(15);
	public static final int RECOVERY_CODES = 10;

	public static final Duration EMAIL_CODE_TIME = Duration.ofMinutes(10);
	public static final Duration EMAIL_RESEND_TIME = Duration.ofSeconds(60);
	public static final Duration EMAIL_WINDOW = Duration.ofHours(1);
	/** Emails to the same user in each {@link #EMAIL_WINDOW} */
	public static final int MAX_EMAILS = 5;

	private static final int RECOVERY_CODE_BYTES = 10; // 80 bits, 16 Base32 characters
	private static final SecureRandom RANDOM = new SecureRandom();

	private static class Row {
		private final String secret;
		private final long lastCounter;
		private final int failedAttempts;
		private final Instant lockedUntil;

		private Row(String secret, long lastCounter, int failedAttempts, Instant lockedUntil) {
			this.secret = secret;
			this.lastCounter = lastCounter;
			this.failedAttempts = failedAttempts;
			this.lockedUntil = lockedUntil;
		}
	}

	private static class EmailRow {
		private final String hash;
		private final Instant expires;
		private final int failedAttempts;
		private final Instant sent;
		private final Instant windowStart;
		private final int sentCount;

		private EmailRow(String hash, Instant expires, int failedAttempts, Instant sent, Instant windowStart, int sentCount) {
			this.hash = hash;
			this.expires = expires;
			this.failedAttempts = failedAttempts;
			this.sent = sent;
			this.windowStart = windowStart;
			this.sentCount = sentCount;
		}
	}

	private JdbcTemplate jdbc;
	private TransactionTemplate transaction;
	private String schema = "";
	private Clock clock = Clock.systemUTC();

	/** The service lives in the core context; the web contexts do not see its beans */
	public static TwoFactorService get() {
		return (TwoFactorService) ServiceLocator.getService(BeansService.class).getBean(BEAN);
	}

	public boolean isEnabled(Long userId) {
		return count("select count(*) from " + schema + "user_two_factor where user_id = ? and enabled = true", userId) > 0;
	}

	/** An administrator made it mandatory for this account */
	public boolean isRequired(Long userId) {
		return count("select count(*) from " + schema + "users where id = ? and two_factor_required = true", userId) > 0;
	}

	/** The password was assigned by somebody else */
	public boolean isPasswordChangeRequired(Long userId) {
		return count("select count(*) from " + schema + "users where id = ? and password_change_required = true", userId) > 0;
	}

	/** Enabled, or mandatory even if the user has not activated it yet: the password alone must not open a web session */
	public boolean isProtected(Long userId) {
		return count(protectedSql("u.id = ?"), userId) > 0;
	}

	public boolean isProtected(String username) {
		return count(protectedSql("lower(u.username) = lower(?)"), username) > 0;
	}

	private String protectedSql(String condition) {
		return "select count(*) from " + schema + "users u left join " + schema
				+ "user_two_factor t on t.user_id = u.id and t.enabled = true where " + condition
				+ " and (u.two_factor_required = true or t.user_id is not null)";
	}

	public int getRemainingRecoveryCodes(Long userId) {
		return count("select count(*) from " + schema + "user_two_factor_code where user_id = ?", userId);
	}

	/**
	 * Starts the enrollment. The second factor is not required until {@link #confirmEnrollment}.
	 *
	 * @return the secret for the authenticator app
	 */
	public String beginEnrollment(Long userId) {
		String secret = Totp.newSecret();
		String encrypted = encrypt(secret);
		return inTransaction(() -> {
			if (isEnabled(userId))
				throw new IllegalStateException("Two factor authentication is already enabled for user " + userId);
			delete(userId);
			jdbc.update("insert into " + schema + "user_two_factor (user_id, secret, enabled, last_counter, failed_attempts, created_at)"
					+ " values (?, ?, false, 0, 0, ?)", userId, encrypted, Timestamp.from(clock.instant()));
			return secret;
		});
	}

	/**
	 * Enables the second factor once the user proves that the app has the secret.
	 *
	 * @return the recovery codes (only their hashes are stored), or null if the code is not valid
	 */
	public List<String> confirmEnrollment(Long userId, String code) {
		return inTransaction(() -> {
			Row row = lock(userId, false);
			if (row == null)
				return null;
			long counter = Totp.verify(decrypt(row.secret), normalize(code), clock.instant().getEpochSecond(), row.lastCounter);
			if (counter < 0)
				return null;
			jdbc.update("update " + schema + "user_two_factor set enabled = true, last_counter = ? where user_id = ?", counter, userId);
			return createRecoveryCodes(userId);
		});
	}

	/** Verifies a code of the app or a recovery code. Each code works only once. */
	public TwoFactorResult verify(Long userId, String code) {
		return inTransaction(() -> check(userId, code));
	}

	/** Replaces the recovery codes. @return null if the code is not valid */
	public List<String> renewRecoveryCodes(Long userId, String code) {
		return inTransaction(() -> check(userId, code) == TwoFactorResult.OK ? createRecoveryCodes(userId) : null);
	}

	/** The user turns off the second factor, proving that they still have it */
	public TwoFactorResult disable(Long userId, String code) {
		return inTransaction(() -> {
			if (isRequired(userId))
				return TwoFactorResult.REQUIRED;
			TwoFactorResult result = check(userId, code);
			if (result == TwoFactorResult.OK)
				delete(userId);
			return result;
		});
	}

	/** For administrators (the user lost the device). The caller checks the permissions. */
	public void reset(Long userId) {
		inTransaction(() -> {
			delete(userId);
			return null;
		});
	}

	/**
	 * New code to verify the email of the user; it replaces the previous one.
	 *
	 * @return null if it is too soon, or there were too many
	 */
	public String createEmailCode(Long userId) {
		return inTransaction(() -> {
			Instant now = clock.instant();
			EmailRow row = lockEmail(userId);
			boolean newWindow = row == null || !row.windowStart.plus(EMAIL_WINDOW).isAfter(now);
			if (row != null && row.sent.plus(EMAIL_RESEND_TIME).isAfter(now))
				return null;
			if (!newWindow && row.sentCount >= MAX_EMAILS)
				return null;

			String code = String.format("%06d", RANDOM.nextInt(1_000_000));
			jdbc.update("delete from " + schema + "user_two_factor_email where user_id = ?", userId);
			jdbc.update("insert into " + schema + "user_two_factor_email (user_id, code_hash, expires_at, failed_attempts, sent_at,"
					+ " window_start, sent_count) values (?, ?, ?, 0, ?, ?, ?)", userId, hash(userId + ":" + code),
					Timestamp.from(now.plus(EMAIL_CODE_TIME)), Timestamp.from(now),
					Timestamp.from(newWindow ? now : row.windowStart), newWindow ? 1 : row.sentCount + 1);
			return code;
		});
	}

	/** @return OK (the code cannot be used again), INVALID, or LOCKED if a new code has to be requested */
	public TwoFactorResult verifyEmailCode(Long userId, String code) {
		return inTransaction(() -> {
			EmailRow row = lockEmail(userId);
			if (row == null || row.hash == null || !row.expires.isAfter(clock.instant()))
				return TwoFactorResult.LOCKED;
			boolean valid = MessageDigest.isEqual(row.hash.getBytes(StandardCharsets.US_ASCII),
					hash(userId + ":" + normalize(code)).getBytes(StandardCharsets.US_ASCII));
			int failed = valid ? 0 : row.failedAttempts + 1;
			boolean discard = valid || failed >= MAX_FAILED_ATTEMPTS;
			// the row stays: it limits the number of emails
			jdbc.update("update " + schema + "user_two_factor_email set code_hash = ?, failed_attempts = ? where user_id = ?",
					discard ? null : row.hash, failed, userId);
			return valid ? TwoFactorResult.OK : discard ? TwoFactorResult.LOCKED : TwoFactorResult.INVALID;
		});
	}

	private EmailRow lockEmail(Long userId) {
		List<EmailRow> rows = jdbc.query("select code_hash, expires_at, failed_attempts, sent_at, window_start, sent_count from "
				+ schema + "user_two_factor_email where user_id = ? for update",
				(rs, i) -> new EmailRow(rs.getString(1), rs.getTimestamp(2).toInstant(), rs.getInt(3),
						rs.getTimestamp(4).toInstant(), rs.getTimestamp(5).toInstant(), rs.getInt(6)), userId);
		return rows.isEmpty() ? null : rows.get(0);
	}

	private TwoFactorResult check(Long userId, String code) {
		Row row = lock(userId, true);
		if (row == null)
			return TwoFactorResult.NOT_ENABLED;

		Instant now = clock.instant();
		if (row.lockedUntil != null && row.lockedUntil.isAfter(now))
			return TwoFactorResult.LOCKED;

		String value = normalize(code);
		long counter = row.lastCounter;
		boolean valid;
		if (value.length() == Totp.DIGITS) {
			long found = Totp.verify(decrypt(row.secret), value, now.getEpochSecond(), row.lastCounter);
			valid = found >= 0;
			if (valid)
				counter = found;
		}
		else {
			valid = jdbc.update("delete from " + schema + "user_two_factor_code where user_id = ? and code_hash = ?", userId,
					hash(value)) > 0;
		}

		if (valid) {
			jdbc.update("update " + schema + "user_two_factor set last_counter = ?, failed_attempts = 0, locked_until = null where user_id = ?",
					counter, userId);
			return TwoFactorResult.OK;
		}

		int failed = row.failedAttempts + 1;
		boolean locked = failed >= MAX_FAILED_ATTEMPTS;
		jdbc.update("update " + schema + "user_two_factor set failed_attempts = ?, locked_until = ? where user_id = ?",
				locked ? 0 : failed, locked ? Timestamp.from(now.plus(LOCK_TIME)) : null, userId);
		return locked ? TwoFactorResult.LOCKED : TwoFactorResult.INVALID;
	}

	/** Row lock: simultaneous attempts are checked one at a time */
	private Row lock(Long userId, boolean enabled) {
		List<Row> rows = jdbc.query("select secret, last_counter, failed_attempts, locked_until from " + schema
				+ "user_two_factor where user_id = ? and enabled = ? for update", (rs, i) -> {
					Timestamp lockedUntil = rs.getTimestamp(4);
					return new Row(rs.getString(1), rs.getLong(2), rs.getInt(3), lockedUntil != null ? lockedUntil.toInstant() : null);
				}, userId, enabled);
		return rows.isEmpty() ? null : rows.get(0);
	}

	private List<String> createRecoveryCodes(Long userId) {
		jdbc.update("delete from " + schema + "user_two_factor_code where user_id = ?", userId);
		List<String> codes = new ArrayList<>();
		for (int i = 0; i < RECOVERY_CODES; i++) {
			byte[] bytes = new byte[RECOVERY_CODE_BYTES];
			RANDOM.nextBytes(bytes);
			String code = new Base32().encodeToString(bytes);
			jdbc.update("insert into " + schema + "user_two_factor_code (user_id, code_hash) values (?, ?)", userId, hash(code));
			codes.add(String.join("-", code.substring(0, 4), code.substring(4, 8), code.substring(8, 12), code.substring(12)));
		}
		return codes;
	}

	private void delete(Long userId) {
		jdbc.update("delete from " + schema + "user_two_factor_code where user_id = ?", userId);
		jdbc.update("delete from " + schema + "user_two_factor where user_id = ?", userId);
	}

	private int count(String sql, Object parameter) {
		return jdbc.queryForObject(sql, Integer.class, parameter);
	}

	private <T> T inTransaction(Supplier<T> work) {
		return transaction.execute(status -> work.get());
	}

	private static String normalize(String code) {
		return code == null ? "" : code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
	}

	/** The recovery codes are random (80 bits): they do not need a slow hash */
	private static String hash(String code) {
		try {
			return Hex.encodeHexString(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	protected String encrypt(String secret) {
		return required(ServiceLocator.getService(EncryptionSystemService.class).encrypt(secret), "encrypt");
	}

	protected String decrypt(String secret) {
		return required(ServiceLocator.getService(EncryptionSystemService.class).decrypt(secret), "decrypt");
	}

	/** The encryption service logs its errors and returns null */
	private static String required(String value, String operation) {
		if (value == null)
			throw new IllegalStateException("Cannot " + operation + " the two factor secret");
		return value;
	}

	public void setDataSource(DataSource dataSource) {
		this.jdbc = new JdbcTemplate(dataSource);
		this.transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
		this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	public void setSchema(String schema) {
		this.schema = schema == null || schema.isBlank() ? "" : schema.trim() + ".";
	}

	public void setClock(Clock clock) {
		this.clock = clock;
	}
}
