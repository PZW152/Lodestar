package dev.zenith.client.mixin.render.dynamic_lights;

import dev.zenith.client.util.DynamicLights;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic light enters where every renderer (chunk meshes, block entities, particles, fluids) asks for light. */
@Mixin(LightCoordsUtil.class)
public abstract class LightCoordsUtilMixin {
	// ModifyReturnValue instead of a cancellable inject: no callback object is allocated on every light lookup (this
	// runs for every vertex of every chunk mesh)
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"))
	private static int zenith$dynamicLight(int coords, LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos) {
		return DynamicLights.apply(coords, pos.getX(), pos.getY(), pos.getZ());
	}
}
