package dev.zenith.client.mixin.render.section_draws;

import dev.zenith.client.util.SectionDrawCache;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CompiledSectionMesh.class)
public abstract class CompiledSectionMeshCacheMixin implements SectionDrawCache {
	@Unique private static final int ZENITH$N = ChunkSectionLayer.values().length;
	@Unique private final SectionRenderDispatcher.RenderSectionBufferSlice[] zenith$slices = new SectionRenderDispatcher.RenderSectionBufferSlice[ZENITH$N];
	@Unique private final DynamicGpuData.ChunkSectionInfo[] zenith$infos = new DynamicGpuData.ChunkSectionInfo[ZENITH$N];
	@Unique private final DynamicGpuData.IndexedDraw[] zenith$draws = new DynamicGpuData.IndexedDraw[ZENITH$N];

	@Unique private final int[] zenith$sliceVersions = new int[ZENITH$N];

	@Override
	public int[] zenith$sliceVersions() {
		return this.zenith$sliceVersions;
	}

	@Override
	public SectionRenderDispatcher.RenderSectionBufferSlice[] zenith$slices() {
		return this.zenith$slices;
	}

	@Override
	public DynamicGpuData.ChunkSectionInfo[] zenith$infos() {
		return this.zenith$infos;
	}

	@Override
	public DynamicGpuData.IndexedDraw[] zenith$draws() {
		return this.zenith$draws;
	}
}
