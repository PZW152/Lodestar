package dev.zenith.client.mixin.render.section_draws;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import dev.zenith.client.util.SectionDrawCache;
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
	 * @author Zenith
	 * @reason reuse the identical record instead of allocating one per section per layer per frame
	 */
	@Overwrite
	public SectionRenderDispatcher.@Nullable RenderSectionBufferSlice getRenderSectionSlice(final SectionMesh sectionMesh, final ChunkSectionLayer layer) {
		SectionRenderDispatcher.SectionUberBuffers uberBuffers = this.chunkUberBuffers.get(layer);
		TlsfAllocator.Allocation vertexSlice = uberBuffers.vertexBuffer().getAllocation(sectionMesh);
		if (vertexSlice == null) {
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
			SectionRenderDispatcher.RenderSectionBufferSlice last = cache.zenith$slices()[layer.ordinal()];
			if (last != null && last.vertexBuffer() == vertexBuffer && last.vertexBufferOffset() == vertexBufferOffset
				&& last.indexBuffer() == indexBuffer && last.indexBufferOffset() == indexBufferOffset) {
				return last;
			}
			SectionRenderDispatcher.RenderSectionBufferSlice slice = new SectionRenderDispatcher.RenderSectionBufferSlice(vertexBuffer, vertexBufferOffset, indexBuffer, indexBufferOffset);
			cache.zenith$slices()[layer.ordinal()] = slice;
			return slice;
		}
		return new SectionRenderDispatcher.RenderSectionBufferSlice(vertexBuffer, vertexBufferOffset, indexBuffer, indexBufferOffset);
	}
}
