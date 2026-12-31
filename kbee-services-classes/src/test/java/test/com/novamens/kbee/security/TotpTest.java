package test.com.novamens.kbee.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.novamens.kbee.security.twofactor.Totp;

public class TotpTest {

	/** Secret of the RFC 6238 test vectors ("12345678901234567890") */
	private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

	@Test
	public void rfc6238Vectors() {
		assertEquals("287082", Totp.code(SECRET, 59 / 30));
		assertEquals("081804", Totp.code(SECRET, 1111111109L / 30));
		assertEquals("353130", Totp.code(SECRET, 20000000000L / 30));
	}

	@Test
	public void acceptsOnePeriodOfDifferenceAndRejectsReuse() {
		long now = 1111111109L;
		long counter = now / 30;
		assertEquals(counter - 1, Totp.verify(SECRET, Totp.code(SECRET, counter - 1), now, 0));
		assertEquals(-1, Totp.verify(SECRET, Totp.code(SECRET, counter - 2), now, 0));
		assertEquals(-1, Totp.verify(SECRET, Totp.code(SECRET, counter), now, counter));
	}
}
