package dev.zenith.mixin.world.random_tick;

import dev.zenith.util.RandomTickMask;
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
	@Unique private RandomTickMask zenith$owner;
	@Unique private int zenith$index;

	/** See {@link RandomTickMask.Section#zenith$tickBits()}; null until first asked for and after a full recount. */
	@Unique private long[] zenith$bits;

	@Shadow
	public abstract boolean isRandomlyTicking();

	@Shadow
	public abstract BlockState getBlockState(int x, int y, int z);

	@Unique
	private static boolean zenith$ticks(BlockState state) {
		return state.isRandomlyTicking() || state.getFluidState().isRandomlyTicking();
	}

	@Override
	public long[] zenith$tickBits() {
		long[] bits = this.zenith$bits;
		if (bits == null) {
			bits = new long[64];
			for (int i = 0; i < 4096; i++) {
				if (zenith$ticks(this.getBlockState(i & 15, i >> 8, (i >> 4) & 15))) bits[i >> 6] |= 1L << i;
			}
			this.zenith$bits = bits;
		}
		return bits;
	}

	@Override
	public void zenith$setTickOwner(RandomTickMask owner, int index) {
		this.zenith$owner = owner;
		this.zenith$index = index;
	}

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("TAIL"))
	private void zenith$updateMaskOnSet(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
		long[] bits = this.zenith$bits;
		if (bits != null) {
			int i = y << 8 | z << 4 | x;
			if (zenith$ticks(state)) bits[i >> 6] |= 1L << i;
			else bits[i >> 6] &= ~(1L << i);
		}
		RandomTickMask owner = this.zenith$owner;
		if (owner != null) owner.zenith$setTickBit(this.zenith$index, this.isRandomlyTicking());
	}

	@Inject(method = "recalcBlockCounts", at = @At("TAIL"))
	private void zenith$updateMaskOnRecalc(CallbackInfo ci) {
		this.zenith$bits = null;
		RandomTickMask owner = this.zenith$owner;
		if (owner != null) owner.zenith$setTickBit(this.zenith$index, this.isRandomlyTicking());
	}
}
