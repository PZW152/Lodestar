package dev.lodestar.mixin.bugfix;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Switching to Spectator already stops item use and riding in vanilla, but not:
 * MC-119754 elytra gliding (attached fireworks keep boosting a spectator), MC-119417 sleeping in a bed,
 * MC-215530 the freezing overlay/damage counter.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSpectatorMixin {
	@Inject(method = "setGameMode", at = @At("RETURN"))
	private void lodestar$cleanUpForSpectator(GameType mode, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() || mode != GameType.SPECTATOR) return;
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (self.isFallFlying()) self.stopFallFlying();
		if (self.isSleeping()) self.stopSleepInBed(true, true);
		self.setTicksFrozen(0);
	}
}
