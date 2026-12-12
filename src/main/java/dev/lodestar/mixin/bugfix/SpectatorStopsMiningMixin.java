package dev.lodestar.mixin.bugfix;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MC-46766 (server half): switching to Spectator mid-mining keeps broadcasting the block-cracking animation. */
@Mixin(ServerPlayerGameMode.class)
public abstract class SpectatorStopsMiningMixin {
	@Shadow protected ServerLevel level;
	@Shadow @Final protected ServerPlayer player;
	@Shadow private boolean isDestroyingBlock;
	@Shadow private BlockPos destroyPos;
	@Shadow private boolean hasDelayedDestroy;
	@Shadow private BlockPos delayedDestroyPos;

	@Inject(method = "changeGameModeForPlayer", at = @At("RETURN"))
	private void lodestar$stopMining(GameType mode, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() || mode != GameType.SPECTATOR) return;
		if (this.isDestroyingBlock) {
			this.level.destroyBlockProgress(this.player.getId(), this.destroyPos, -1);
			this.isDestroyingBlock = false;
		}
		if (this.hasDelayedDestroy) {
			this.level.destroyBlockProgress(this.player.getId(), this.delayedDestroyPos, -1);
			this.hasDelayedDestroy = false;
		}
	}
}
