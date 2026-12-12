package dev.lodestar.mixin.world.fast_leaf_decay;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fast leaf decay: leaves cut off from their tree fall within about 1-5 seconds instead of waiting for random
 * ticks (on average more than a minute, longer with a low randomTickSpeed). The decision is vanilla's own
 * (distance 7, not player-placed), only the waiting changes; drops are the same.
 */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin {
	@Shadow
	protected abstract boolean decaying(BlockState state);

	@Shadow
	protected abstract void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random);

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void lodestar$decayNow(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (this.decaying(state)) {
			this.randomTick(state, level, pos, random);
			ci.cancel();
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void lodestar$scheduleDecay(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		BlockState now = level.getBlockState(pos);
		if (now.getBlock() == (Object) this && this.decaying(now)) {
			level.scheduleTick(pos, now.getBlock(), 20 + random.nextInt(80));
		}
	}
}
