package dev.zenith.client.util;

/** Implemented by CompiledSectionMesh via mixin: per-UberGpuBuffer allocation slots. */
public interface AllocationSlots {
	Object zenith$getSlot(int id);

	void zenith$setSlot(int id, Object value);

	/** Bumped on every slot change: anything derived from this mesh's allocations is stale once it moves. */
	int zenith$slotVersion();
}
