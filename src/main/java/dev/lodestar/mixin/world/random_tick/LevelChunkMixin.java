package dev.lodestar.mixin.world.random_tick;

import dev.lodestar.util.RandomTickMask;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin implements RandomTickMask {
	@Unique private long lodestar$tickMask;
	@Unique private boolean lodestar$tickMaskValid;

	@Inject(
		method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V",
		at = @At("TAIL")
	)
	private void lodestar$adoptSections(CallbackInfo ci) {
		LevelChunkSection[] sections = ((LevelChunk) (Object) this).getSections();
		if (sections.length > 64) return;
		long mask = 0L;
		for (int i = 0; i < sections.length; i++) {
			((RandomTickMask.Section) sections[i]).lodestar$setTickOwner(this, i);
			if (sections[i].isRandomlyTicking()) mask |= 1L << i;
		}
		this.lodestar$tickMask = mask;
		this.lodestar$tickMaskValid = true;
	}

	@Override
	public boolean lodestar$tickMaskValid() {
		return this.lodestar$tickMaskValid;
	}

	@Override
	public long lodestar$tickMask() {
		return this.lodestar$tickMask;
	}

	@Override
	public void lodestar$setTickBit(int index, boolean ticking) {
		if (ticking) this.lodestar$tickMask |= 1L << index;
		else this.lodestar$tickMask &= ~(1L << index);
	}
}
