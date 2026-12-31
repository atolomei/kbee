package test.com.novamens.kbee.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import com.novamens.kbee.security.twofactor.Totp;
import com.novamens.kbee.security.twofactor.TwoFactorResult;
import com.novamens.kbee.security.twofactor.TwoFactorService;
import com.novamens.kbee.security.twofactor.TwoFactorSetup;
import com.novamens.kbee.security.twofactor.TwoFactorSetup.Step;

public class TwoFactorServiceTest {

	private static final Long OPTIONAL = 1L;
	private static final Long REQUIRED = 2L;

	private static class TestClock extends Clock {
		private Instant now = Instant.parse("2027-01-04T12:00:00Z");
		@Override
		public Instant instant() {
			return now;
		}
		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}
		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
		private void advance(Duration time) {
			now = now.plus(time);
		}
	}

	private final TestClock clock = new TestClock();
	private TwoFactorService service;

	@BeforeEach
	public void createDatabase() {
		JdbcDataSource dataSource = new JdbcDataSource();
		dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		// like db-evolution v9.0.xml
		jdbc.execute("create table users (id bigint primary key, username varchar(120), two_factor_required boolean default false not null,"
				+ " password_change_required boolean default false not null)");
		jdbc.execute("create table user_two_factor (user_id bigint primary key, secret varchar(1024) not null, enabled boolean not null,"
				+ " last_counter bigint not null, failed_attempts int not null, locked_until timestamp with time zone,"
				+ " created_at timestamp with time zone not null)");
		jdbc.execute("create table user_two_factor_code (user_id bigint, code_hash varchar(64), primary key (user_id, code_hash))");
		jdbc.execute("create table user_two_factor_email (user_id bigint primary key, code_hash varchar(64),"
				+ " expires_at timestamp with time zone, failed_attempts int not null, sent_at timestamp with time zone not null,"
				+ " window_start timestamp with time zone not null, sent_count int not null)");
		jdbc.update("insert into users values (1, 'optional@test', false, false), (2, 'required@test', true, true)");

		service = new TwoFactorService() {
			@Override
			protected String encrypt(String secret) {
				return "*" + secret;
			}
			@Override
			protected String decrypt(String secret) {
				return secret.substring(1);
			}
		};
		service.setDataSource(dataSource);
		service.setClock(clock);
	}

	private String appCode(String secret) {
		return Totp.code(secret, clock.instant().getEpochSecond() / Totp.PERIOD_SECONDS);
	}

	private static String wrong(String code) {
		return code.startsWith("0") ? "1" + code.substring(1) : "0" + code.substring(1);
	}

	@Test
	public void requiredUserIsProtectedBeforeActivating() {
		assertTrue(service.isProtected(REQUIRED));
		assertTrue(service.isProtected("REQUIRED@test"));
		assertFalse(service.isEnabled(REQUIRED));
		assertFalse(service.isProtected(OPTIONAL));
		assertFalse(service.isProtected("optional@test"));
		assertFalse(service.isProtected("nobody@test"));
		assertTrue(service.isPasswordChangeRequired(REQUIRED));
		assertFalse(service.isPasswordChangeRequired(OPTIONAL));
	}

	@Test
	public void optionalUserIsProtectedOnlyAfterConfirming() {
		String secret = service.beginEnrollment(OPTIONAL);
		assertFalse(service.isProtected(OPTIONAL));
		assertNotNull(service.confirmEnrollment(OPTIONAL, appCode(secret)));
		assertTrue(service.isProtected(OPTIONAL));
		clock.advance(Duration.ofMinutes(1));
		assertEquals(TwoFactorResult.OK, service.disable(OPTIONAL, appCode(secret)));
		assertFalse(service.isProtected(OPTIONAL));
	}

	@Test
	public void requiredUserCannotDisableButAdministratorCanReset() {
		String secret = service.beginEnrollment(REQUIRED);
		service.confirmEnrollment(REQUIRED, appCode(secret));
		clock.advance(Duration.ofMinutes(1));
		assertEquals(TwoFactorResult.REQUIRED, service.disable(REQUIRED, appCode(secret)));
		assertTrue(service.isEnabled(REQUIRED));
		service.reset(REQUIRED);
		assertFalse(service.isEnabled(REQUIRED));
		assertTrue(service.isProtected(REQUIRED));
	}

	@Test
	public void emailCodeWorksOnce() {
		String code = service.createEmailCode(REQUIRED);
		assertEquals(TwoFactorResult.LOCKED, service.verifyEmailCode(OPTIONAL, code));
		assertEquals(TwoFactorResult.INVALID, service.verifyEmailCode(REQUIRED, wrong(code)));
		assertEquals(TwoFactorResult.INVALID, service.verifyEmailCode(REQUIRED, null));
		assertEquals(TwoFactorResult.OK, service.verifyEmailCode(REQUIRED, code));
		assertEquals(TwoFactorResult.LOCKED, service.verifyEmailCode(REQUIRED, code));
	}

	@Test
	public void emailCodeExpires() {
		String code = service.createEmailCode(REQUIRED);
		clock.advance(TwoFactorService.EMAIL_CODE_TIME);
		assertEquals(TwoFactorResult.LOCKED, service.verifyEmailCode(REQUIRED, code));
	}

	@Test
	public void emailCodeIsDiscardedAfterTooManyAttempts() {
		String code = service.createEmailCode(REQUIRED);
		for (int i = 1; i < TwoFactorService.MAX_FAILED_ATTEMPTS; i++)
			assertEquals(TwoFactorResult.INVALID, service.verifyEmailCode(REQUIRED, wrong(code)));
		assertEquals(TwoFactorResult.LOCKED, service.verifyEmailCode(REQUIRED, wrong(code)));
		assertEquals(TwoFactorResult.LOCKED, service.verifyEmailCode(REQUIRED, code));
	}

	@Test
	public void emailsAreLimited() {
		assertNotNull(service.createEmailCode(REQUIRED));
		assertNull(service.createEmailCode(REQUIRED));
		for (int i = 1; i < TwoFactorService.MAX_EMAILS; i++) {
			clock.advance(TwoFactorService.EMAIL_RESEND_TIME);
			assertNotNull(service.createEmailCode(REQUIRED));
		}
		clock.advance(TwoFactorService.EMAIL_RESEND_TIME);
		assertNull(service.createEmailCode(REQUIRED));
		clock.advance(TwoFactorService.EMAIL_WINDOW);
		assertNotNull(service.createEmailCode(REQUIRED));
	}

	private TwoFactorSetup newSetup(boolean passwordChangeRequired) {
		return new TwoFactorSetup(REQUIRED, passwordChangeRequired) {
			private static final long serialVersionUID = 1L;
			@Override
			protected TwoFactorService service() {
				return service;
			}
		};
	}

	@Test
	public void setupGoesThroughAllTheSteps() {
		TwoFactorSetup setup = newSetup(true);
		assertEquals(Step.EMAIL, setup.getStep());
		assertThrows(IllegalStateException.class, setup::getSecret);
		assertThrows(IllegalStateException.class, setup::setPasswordChanged);
		String emailCode = setup.createEmailCode();
		assertEquals(TwoFactorResult.INVALID, setup.verifyEmailCode(wrong(emailCode)));
		assertEquals(Step.EMAIL, setup.getStep());
		assertEquals(TwoFactorResult.OK, setup.verifyEmailCode(emailCode));

		assertEquals(Step.PASSWORD, setup.getStep());
		assertThrows(IllegalStateException.class, setup::getSecret);
		setup.setPasswordChanged();

		assertEquals(Step.APP, setup.getStep());
		String secret = setup.getSecret();
		assertEquals(secret, setup.getSecret());
		assertFalse(setup.confirm(wrong(appCode(secret))));
		assertFalse(service.isEnabled(REQUIRED));
		assertThrows(IllegalStateException.class, setup::getRecoveryCodes);
		assertTrue(setup.confirm(appCode(secret)));

		assertEquals(Step.CODES, setup.getStep());
		assertTrue(service.isEnabled(REQUIRED));
		assertEquals(TwoFactorService.RECOVERY_CODES, setup.getRecoveryCodes().size());
		assertEquals(TwoFactorResult.OK, service.verify(REQUIRED, setup.getRecoveryCodes().get(0)));
		assertNotEquals(TwoFactorResult.OK, service.verify(REQUIRED, setup.getRecoveryCodes().get(0)));
	}

	@Test
	public void setupSkipsThePasswordChosenByTheUser() {
		TwoFactorSetup setup = newSetup(false);
		assertEquals(TwoFactorResult.OK, setup.verifyEmailCode(setup.createEmailCode()));
		assertEquals(Step.APP, setup.getStep());
	}
}
