package dev.lodestar.client.mixin.render.section_draws;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import dev.lodestar.client.util.AllocationSlots;
import dev.lodestar.client.util.SectionDrawCache;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Vanilla allocates a new slice record for every visible section and layer every frame. The record only changes
 * when the section's memory moves in the uber buffer, so the previous one is returned when every field is equal.
 */
@Mixin(SectionRenderDispatcher.class)
public abstract class SectionRenderDispatcherSliceMixin {
	@Shadow @Final private Map<ChunkSectionLayer, SectionRenderDispatcher.SectionUberBuffers> chunkUberBuffers;

	/**
	 * @author Lodestar
	 * @reason reuse the identical record instead of allocating one per section per layer per frame
	 */
	@Overwrite
	public SectionRenderDispatcher.@Nullable RenderSectionBufferSlice getRenderSectionSlice(final SectionMesh sectionMesh, final ChunkSectionLayer layer) {
		// the slice only depends on this mesh's two allocations in this layer, which only change through a slot
		// update (uber_lookup), and that bumps the mesh's slot version: an unchanged version means an unchanged slice
		int version = 0;
		boolean versioned = sectionMesh instanceof AllocationSlots slots && sectionMesh instanceof SectionDrawCache;
		if (versioned) {
			version = ((AllocationSlots) sectionMesh).lodestar$slotVersion();
			SectionDrawCache cache = (SectionDrawCache) sectionMesh;
			SectionRenderDispatcher.RenderSectionBufferSlice cached = cache.lodestar$slices()[layer.ordinal()];
			if (cached != null && cache.lodestar$sliceVersions()[layer.ordinal()] == version && !dev.lodestar.util.Verify.ENABLED) return cached;
		}
		SectionRenderDispatcher.SectionUberBuffers uberBuffers = this.chunkUberBuffers.get(layer);
		TlsfAllocator.Allocation vertexSlice = uberBuffers.vertexBuffer().getAllocation(sectionMesh);
		if (vertexSlice == null) {
			if (versioned) ((SectionDrawCache) sectionMesh).lodestar$slices()[layer.ordinal()] = null;
			return null;
		}

		long vertexBufferOffset = vertexSlice.getOffsetFromHeap();
		TlsfAllocator.Allocation indexSlice = uberBuffers.indexBuffer().getAllocation(sectionMesh);
		long indexBufferOffset = 0L;
		GpuBuffer indexBuffer = null;
		if (indexSlice != null) {
			indexBufferOffset = indexSlice.getOffsetFromHeap();
			indexBuffer = uberBuffers.indexBuffer().getGpuBuffer(indexSlice);
		}

		GpuBuffer vertexBuffer = uberBuffers.vertexBuffer().getGpuBuffer(vertexSlice);
		if (sectionMesh instanceof SectionDrawCache cache) {
			SectionRenderDispatcher.RenderSectionBufferSlice last = cache.lodestar$slices()[layer.ordinal()];
			if (last != null && last.vertexBuffer() == vertexBuffer && last.vertexBufferOffset() == vertexBufferOffset
				&& last.indexBuffer() == indexBuffer && last.indexBufferOffset() == indexBufferOffset) {
				if (versioned) {
					if (dev.lodestar.util.Verify.ENABLED && cache.lodestar$sliceVersions()[layer.ordinal()] == version) {
						dev.lodestar.util.Verify.check("render.slice_cache", true, () -> "");
					}
					cache.lodestar$sliceVersions()[layer.ordinal()] = version;
				}
				return last;
			}
			if (dev.lodestar.util.Verify.ENABLED && versioned && last != null) {
				int cachedVersion = cache.lodestar$sliceVersions()[layer.ordinal()];
				dev.lodestar.util.Verify.check("render.slice_cache", cachedVersion != version, () -> "slice changed without slot version bump");
			}
			SectionRenderDispatcher.RenderSectionBufferSlice slice = new SectionRenderDispatcher.RenderSectionBufferSlice(vertexBuffer, vertexBufferOffset, indexBuffer, indexBufferOffset);
			cache.lodestar$slices()[layer.ordinal()] = slice;
			if (versioned) cache.lodestar$sliceVersions()[layer.ordinal()] = version;
			return slice;
		}
		return new SectionRenderDispatcher.RenderSectionBufferSlice(vertexBuffer, vertexBufferOffset, indexBuffer, indexBufferOffset);
	}
}
