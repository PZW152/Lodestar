package dev.zenith.util;

import dev.zenith.Zenith;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** -Dzenith.verify=true: shortcuts also run the vanilla computation and log any disagreement. */
public final class Verify {
	public static final boolean ENABLED = Boolean.getBoolean("zenith.verify");
	private static final ConcurrentHashMap<String, AtomicLong[]> STATS = new ConcurrentHashMap<>();

	private Verify() {
	}

	public static void check(String feature, boolean ok, Supplier<String> detail) {
		AtomicLong[] s = STATS.computeIfAbsent(feature, k -> new AtomicLong[] {new AtomicLong(), new AtomicLong()});
		s[0].incrementAndGet();
		if (!ok && s[1].incrementAndGet() <= 10) Zenith.LOGGER.warn("[VERIFY] {} mismatch {}", feature, detail.get());
	}

	public static void report() {
		STATS.forEach((k, s) -> Zenith.LOGGER.info("[VERIFY] {}: checks={} mismatches={}", k, s[0].get(), s[1].get()));
	}
}
