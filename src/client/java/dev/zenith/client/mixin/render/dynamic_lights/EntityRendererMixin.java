package dev.zenith.client.mixin.render.dynamic_lights;

import dev.zenith.client.util.DynamicLights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entities (and the first-person hand) standing in dynamic light are lit by it. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {
	@Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
	private void zenith$dynamicLight(T entity, float partialTickTime, CallbackInfoReturnable<Integer> cir) {
		int coords = cir.getReturnValueI();
		BlockPos pos = BlockPos.containing(entity.getLightProbePosition(partialTickTime));
		int lit = DynamicLights.apply(coords, pos.getX(), pos.getY(), pos.getZ());
		if (lit != coords) cir.setReturnValue(lit);
	}
}
