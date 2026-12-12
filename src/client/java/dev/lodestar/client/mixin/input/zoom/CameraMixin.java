package dev.lodestar.client.mixin.input.zoom;

import dev.lodestar.client.util.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void lodestar$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (Zoom.zoomed()) cir.setReturnValue((float) (cir.getReturnValueF() / Zoom.factor(partialTicks)));
	}

	@Inject(method = "tickFov", at = @At("TAIL"))
	private void lodestar$tickZoom(CallbackInfo ci) {
		Zoom.tick();
	}
}
