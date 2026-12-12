package dev.lodestar.mixin.core;

import dev.lodestar.bench.ServerBenchmark;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerBenchMixin {
	@Inject(method = "tickServer", at = @At("HEAD"))
	private void lodestar$benchStart(BooleanSupplier haveTime, CallbackInfo ci) {
		if (ServerBenchmark.ENABLED) ServerBenchmark.onTickStart();
	}

	@Inject(method = "tickServer", at = @At("TAIL"))
	private void lodestar$benchEnd(BooleanSupplier haveTime, CallbackInfo ci) {
		if (ServerBenchmark.ENABLED) ServerBenchmark.onTickEnd((MinecraftServer) (Object) this);
	}
}
