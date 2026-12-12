package dev.lodestar.client.mixin.core;

import dev.lodestar.Lodestar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Benchmark bookkeeping: how long leaving a world blocks the game. */
@Mixin(Minecraft.class)
public abstract class DisconnectTimerMixin {
	@Unique private long lodestar$disconnectStart;

	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
	private void lodestar$start(Screen screen, boolean keepPacks, boolean stopSound, CallbackInfo ci) {
		this.lodestar$disconnectStart = System.nanoTime();
	}

	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("RETURN"))
	private void lodestar$end(Screen screen, boolean keepPacks, boolean stopSound, CallbackInfo ci) {
		Lodestar.LOGGER.info("[QUIT] leaving the world blocked the game for {} ms", (System.nanoTime() - this.lodestar$disconnectStart) / 1_000_000);
	}
}
