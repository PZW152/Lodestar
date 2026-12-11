package dev.zenith.client.util;

/** Implemented by CompiledSectionMesh via mixin: per-UberGpuBuffer allocation slots. */
public interface AllocationSlots {
	Object zenith$getSlot(int id);

	void zenith$setSlot(int id, Object value);
}
