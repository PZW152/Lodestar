package dev.lodestar.client.mixin.render.section_draws;

import dev.lodestar.client.util.SectionDrawCache;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CompiledSectionMesh.class)
public abstract class CompiledSectionMeshCacheMixin implements SectionDrawCache {
	@Unique private static final int LODESTAR$N = ChunkSectionLayer.values().length;
	@Unique private final SectionRenderDispatcher.RenderSectionBufferSlice[] lodestar$slices = new SectionRenderDispatcher.RenderSectionBufferSlice[LODESTAR$N];
	@Unique private final DynamicGpuData.ChunkSectionInfo[] lodestar$infos = new DynamicGpuData.ChunkSectionInfo[LODESTAR$N];
	@Unique private final DynamicGpuData.IndexedDraw[] lodestar$draws = new DynamicGpuData.IndexedDraw[LODESTAR$N];

	@Unique private final int[] lodestar$sliceVersions = new int[LODESTAR$N];

	@Override
	public int[] lodestar$sliceVersions() {
		return this.lodestar$sliceVersions;
	}

	@Override
	public SectionRenderDispatcher.RenderSectionBufferSlice[] lodestar$slices() {
		return this.lodestar$slices;
	}

	@Override
	public DynamicGpuData.ChunkSectionInfo[] lodestar$infos() {
		return this.lodestar$infos;
	}

	@Override
	public DynamicGpuData.IndexedDraw[] lodestar$draws() {
		return this.lodestar$draws;
	}
}
