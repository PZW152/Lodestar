package dev.zenith.client.mixin.input.zoom;

import dev.zenith.client.util.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void zenith$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (Zoom.zoomed()) cir.setReturnValue((float) (cir.getReturnValueF() / Zoom.factor(partialTicks)));
	}

	@Inject(method = "tickFov", at = @At("TAIL"))
	private void zenith$tickZoom(CallbackInfo ci) {
		Zoom.tick();
	}
}
