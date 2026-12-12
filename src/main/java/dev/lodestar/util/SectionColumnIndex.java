package dev.lodestar.util;

/** Implemented by SectionStorage via mixin. */
public interface SectionColumnIndex {
	/**
	 * True when the chunk column has been unpacked and none of its sections hold data,
	 * so a search can skip all of its section lookups without changing results or side effects.
	 */
	boolean lodestar$isColumnKnownEmpty(int chunkX, int chunkZ, int anySectionY);
}
