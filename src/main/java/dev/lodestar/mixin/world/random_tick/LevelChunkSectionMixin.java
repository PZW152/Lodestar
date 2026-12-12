package dev.lodestar.mixin.world.random_tick;

import dev.lodestar.util.RandomTickMask;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionMixin implements RandomTickMask.Section {
	@Unique private RandomTickMask lodestar$owner;
	@Unique private int lodestar$index;

	/** See {@link RandomTickMask.Section#lodestar$tickBits()}; null until first asked for and after a full recount. */
	@Unique private long[] lodestar$bits;

	@Shadow
	public abstract boolean isRandomlyTicking();

	@Shadow
	public abstract BlockState getBlockState(int x, int y, int z);

	@Unique
	private static boolean lodestar$ticks(BlockState state) {
		return state.isRandomlyTicking() || state.getFluidState().isRandomlyTicking();
	}

	@Override
	public long[] lodestar$tickBits() {
		long[] bits = this.lodestar$bits;
		if (bits == null) {
			bits = new long[64];
			for (int i = 0; i < 4096; i++) {
				if (lodestar$ticks(this.getBlockState(i & 15, i >> 8, (i >> 4) & 15))) bits[i >> 6] |= 1L << i;
			}
			this.lodestar$bits = bits;
		}
		return bits;
	}

	@Override
	public void lodestar$setTickOwner(RandomTickMask owner, int index) {
		this.lodestar$owner = owner;
		this.lodestar$index = index;
	}

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("TAIL"))
	private void lodestar$updateMaskOnSet(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
		long[] bits = this.lodestar$bits;
		if (bits != null) {
			int i = y << 8 | z << 4 | x;
			if (lodestar$ticks(state)) bits[i >> 6] |= 1L << i;
			else bits[i >> 6] &= ~(1L << i);
		}
		RandomTickMask owner = this.lodestar$owner;
		if (owner != null) owner.lodestar$setTickBit(this.lodestar$index, this.isRandomlyTicking());
	}

	@Inject(method = "recalcBlockCounts", at = @At("TAIL"))
	private void lodestar$updateMaskOnRecalc(CallbackInfo ci) {
		this.lodestar$bits = null;
		RandomTickMask owner = this.lodestar$owner;
		if (owner != null) owner.lodestar$setTickBit(this.lodestar$index, this.isRandomlyTicking());
	}
}
