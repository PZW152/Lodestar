package dev.lodestar.util;

/** Implemented by BlockState via mixin: packed (tagGeneration &lt;&lt; 8 | pathTypeOrdinal + 1), 0 = unknown. */
public interface PathTypeHolder {
	int lodestar$getPackedPathType();

	void lodestar$setPackedPathType(int packed);
}
