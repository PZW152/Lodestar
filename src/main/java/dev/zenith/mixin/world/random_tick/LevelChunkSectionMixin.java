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

	@Shadow
	public abstract boolean isRandomlyTicking();

	@Override
	public void zenith$setTickOwner(RandomTickMask owner, int index) {
		this.zenith$owner = owner;
		this.zenith$index = index;
	}

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("TAIL"))
	private void zenith$updateMaskOnSet(CallbackInfoReturnable<BlockState> cir) {
		RandomTickMask owner = this.zenith$owner;
		if (owner != null) owner.zenith$setTickBit(this.zenith$index, this.isRandomlyTicking());
	}

	@Inject(method = "recalcBlockCounts", at = @At("TAIL"))
	private void zenith$updateMaskOnRecalc(CallbackInfo ci) {
		RandomTickMask owner = this.zenith$owner;
		if (owner != null) owner.zenith$setTickBit(this.zenith$index, this.isRandomlyTicking());
	}
}
