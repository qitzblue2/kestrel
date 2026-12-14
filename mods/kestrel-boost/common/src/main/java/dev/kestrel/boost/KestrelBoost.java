package dev.kestrel.boost;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Kestrel Boost: small speed-ups that change nothing about how the game looks or plays. */
public final class KestrelBoost {
	public static final String MOD_ID = "kestrelboost";
	public static final Logger LOG = LoggerFactory.getLogger("Kestrel Boost");

	private KestrelBoost() {}

	public static void init() {
		LOG.info("Kestrel Boost ready");
	}
}
