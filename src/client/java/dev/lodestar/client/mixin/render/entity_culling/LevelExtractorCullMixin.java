package dev.lodestar.client.mixin.render.entity_culling;

import dev.lodestar.client.util.EntityOcclusion;
import dev.lodestar.client.util.SectionStamp;
import dev.lodestar.util.Verify;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorCullMixin {
	@Shadow @Final private LevelRenderer levelRenderer;
	@Shadow @Final private Minecraft minecraft;

	@Inject(method = "applyFrustum", at = @At("TAIL"))
	private void lodestar$stampVisible(Frustum frustum, CallbackInfo ci) {
		int gen = ++EntityOcclusion.generation;
		for (SectionRenderDispatcher.RenderSection section : this.levelRenderer.visibleSections()) {
			((SectionStamp) section).lodestar$setStamp(gen);
		}
	}

	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "isEntityVisible", at = @At("RETURN"))
	private boolean lodestar$occlusionCull(boolean visible, Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTicks, long fade) {
		return visible && !EntityOcclusion.isOccluded(this.minecraft, this.levelRenderer.viewArea(), entity, camX, camY, camZ);
	}
}
