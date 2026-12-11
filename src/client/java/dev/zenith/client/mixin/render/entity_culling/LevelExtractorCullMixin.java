package dev.zenith.client.mixin.render.entity_culling;

import dev.zenith.client.util.EntityOcclusion;
import dev.zenith.client.util.SectionStamp;
import dev.zenith.util.Verify;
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
	private void zenith$stampVisible(Frustum frustum, CallbackInfo ci) {
		int gen = ++EntityOcclusion.generation;
		for (SectionRenderDispatcher.RenderSection section : this.levelRenderer.visibleSections()) {
			((SectionStamp) section).zenith$setStamp(gen);
		}
	}

	@Inject(method = "isEntityVisible", at = @At("RETURN"), cancellable = true)
	private void zenith$occlusionCull(Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTicks, long fade,
		CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && EntityOcclusion.isOccluded(this.minecraft, this.levelRenderer.viewArea(), entity, camX, camY, camZ)) {
			cir.setReturnValue(false);
		}
	}
}
