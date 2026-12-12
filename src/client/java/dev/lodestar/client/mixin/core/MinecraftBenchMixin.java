package dev.lodestar.client.mixin.core;

import dev.lodestar.client.bench.ClientBenchmark;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftBenchMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void lodestar$benchTick(CallbackInfo ci) {
		if (ClientBenchmark.ENABLED) ClientBenchmark.onTick((Minecraft) (Object) this);
	}

	@Inject(method = "renderFrame", at = @At("TAIL"))
	private void lodestar$benchFrame(boolean advanceGameTime, CallbackInfo ci) {
		if (ClientBenchmark.ENABLED) ClientBenchmark.onFrameEnd((Minecraft) (Object) this);
	}
}
