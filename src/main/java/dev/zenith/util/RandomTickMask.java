package dev.zenith.util;

/**
 * Per-chunk bit set of the sections that hold a randomly ticking block or fluid, kept current by every section write.
 * Bit i equals sections[i].isRandomlyTicking() at all times, so random ticking can skip the other sections without
 * touching them (one cache miss each, ~24 per chunk per tick).
 */
public interface RandomTickMask {
	boolean zenith$tickMaskValid();

	long zenith$tickMask();

	void zenith$setTickBit(int index, boolean ticking);

	interface Section {
		void zenith$setTickOwner(RandomTickMask owner, int index);

		/** 4096 bits, index y << 8 | z << 4 | x: block or fluid at that position random-ticks. Built on first use, then kept current. */
		long[] zenith$tickBits();
	}
}
