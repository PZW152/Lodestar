package dev.zenith.client.mixin.render.section_draws;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every frame, for every visible chunk section and every render layer, vanilla looks up the GPU buffer slices
 * (two HashMap lookups plus an allocation) before checking whether the section has any geometry in that layer
 * at all. Most sections only use one or two layers, so the lookup is skipped when there is nothing to draw.
 * getRenderSectionSlice is a pure getter and its result is discarded in that case, so output is unchanged.
 * Also: no ChunkSectionLayer.values() clone per visible section, and the per-frame section info list is
 * allocated at its final size instead of regrowing through ~10 copies every frame.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Unique private static final ChunkSectionLayer[] ZENITH$LAYERS = ChunkSectionLayer.values();

	@Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

	@Redirect(method = "extractSectionDrawGroups", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;values()[Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;"))
	private ChunkSectionLayer[] zenith$cachedLayers() {
		return ZENITH$LAYERS; // only iterated, never written
	}

	@Redirect(method = "prepareChunkRendersIndirect", at = @At(value = "NEW", target = "()Ljava/util/ArrayList;", ordinal = 0))
	private ArrayList<?> zenith$presizedSectionInfos() {
		return new ArrayList<>(this.visibleSections.size() * 2 + 16);
	}

	@WrapOperation(
		method = "extractSectionDrawGroups",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;getRenderSectionSlice(Lnet/minecraft/client/renderer/chunk/SectionMesh;Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSectionBufferSlice;")
	)
	private SectionRenderDispatcher.RenderSectionBufferSlice zenith$skipEmptyLayers(
		SectionRenderDispatcher dispatcher, SectionMesh mesh, ChunkSectionLayer layer,
		Operation<SectionRenderDispatcher.RenderSectionBufferSlice> original,
		@Local SectionMesh.SectionDraw draw
	) {
		return draw == null ? null : original.call(dispatcher, mesh, layer);
	}
}
