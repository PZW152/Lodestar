package dev.zenith.util;

/** Implemented by BlockState via mixin: packed (tagGeneration &lt;&lt; 8 | pathTypeOrdinal + 1), 0 = unknown. */
public interface PathTypeHolder {
	int zenith$getPackedPathType();

	void zenith$setPackedPathType(int packed);
}
