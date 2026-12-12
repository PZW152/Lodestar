package dev.lodestar.client.mixin.bugfix.telemetry;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MC-237493: the required telemetry cannot be turned off in vanilla. Lodestar turns all telemetry off. */
@Mixin(Minecraft.class)
public abstract class NoTelemetryMixin {
	@Inject(method = "allowsTelemetry", at = @At("HEAD"), cancellable = true)
	private void lodestar$off(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
