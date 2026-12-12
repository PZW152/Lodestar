package dev.lodestar.client.mixin.bugfix.spectator_overlays;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-46766 (client half): the local cracking animation and break progress survive a switch to Spectator. */
@Mixin(MultiPlayerGameMode.class)
public abstract class SpectatorStopsMiningClientMixin {
	@Shadow
	public abstract void stopDestroyBlock();

	@Inject(method = "setLocalMode(Lnet/minecraft/world/level/GameType;)V", at = @At("TAIL"))
	private void lodestar$stop(GameType mode, CallbackInfo ci) {
		if (mode == GameType.SPECTATOR) this.stopDestroyBlock();
	}

	@Inject(method = "setLocalMode(Lnet/minecraft/world/level/GameType;Lnet/minecraft/world/level/GameType;)V", at = @At("TAIL"))
	private void lodestar$stop2(GameType mode, GameType previous, CallbackInfo ci) {
		if (mode == GameType.SPECTATOR) this.stopDestroyBlock();
	}
}
