package dev.lodestar.client.util;

import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

/** Last per-layer draw records of a compiled section mesh, reused while their values stay the same. */
public interface SectionDrawCache {
	SectionRenderDispatcher.RenderSectionBufferSlice[] lodestar$slices();

	DynamicGpuData.ChunkSectionInfo[] lodestar$infos();

	DynamicGpuData.IndexedDraw[] lodestar$draws();

	/** Slot version of the mesh when each cached slice was built (see AllocationSlots), per layer. */
	int[] lodestar$sliceVersions();
}
