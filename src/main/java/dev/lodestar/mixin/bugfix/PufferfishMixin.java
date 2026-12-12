package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-155509: a puffed pufferfish keeps stinging players and mobs during its death animation. */
@Mixin(Pufferfish.class)
public abstract class PufferfishMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void lodestar$deadDoNotSting(Player player, CallbackInfo ci) {
		if (!((Pufferfish) (Object) this).isAlive()) ci.cancel();
	}

	@Inject(method = "touch", at = @At("HEAD"), cancellable = true)
	private void lodestar$deadDoNotStingMobs(ServerLevel level, Mob mob, CallbackInfo ci) {
		if (!((Pufferfish) (Object) this).isAlive()) ci.cancel();
	}
}
