package dev.lodestar.client.util;

/** Implemented by CompiledSectionMesh via mixin: per-UberGpuBuffer allocation slots. */
public interface AllocationSlots {
	Object lodestar$getSlot(int id);

	void lodestar$setSlot(int id, Object value);

	/** Bumped on every slot change: anything derived from this mesh's allocations is stale once it moves. */
	int lodestar$slotVersion();
}
