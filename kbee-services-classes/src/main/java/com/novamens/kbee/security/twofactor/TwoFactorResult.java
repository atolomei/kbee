package com.novamens.kbee.security.twofactor;

public enum TwoFactorResult {
	OK,
	INVALID,
	/** Too many wrong codes, see {@link TwoFactorService#LOCK_TIME} */
	LOCKED,
	NOT_ENABLED,
	/** The user cannot turn it off: it is mandatory for the account */
	REQUIRED
}
