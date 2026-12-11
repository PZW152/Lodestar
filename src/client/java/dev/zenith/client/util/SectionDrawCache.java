package dev.zenith.client.util;

import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

/** Last per-layer draw records of a compiled section mesh, reused while their values stay the same. */
public interface SectionDrawCache {
	SectionRenderDispatcher.RenderSectionBufferSlice[] zenith$slices();

	DynamicGpuData.ChunkSectionInfo[] zenith$infos();

	DynamicGpuData.IndexedDraw[] zenith$draws();

	/** Slot version of the mesh when each cached slice was built (see AllocationSlots), per layer. */
	int[] zenith$sliceVersions();
}
