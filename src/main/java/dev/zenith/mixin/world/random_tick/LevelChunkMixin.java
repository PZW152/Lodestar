package dev.zenith.mixin.world.random_tick;

import dev.zenith.util.RandomTickMask;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin implements RandomTickMask {
	@Unique private long zenith$tickMask;
	@Unique private boolean zenith$tickMaskValid;

	@Inject(
		method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V",
		at = @At("TAIL")
	)
	private void zenith$adoptSections(CallbackInfo ci) {
		LevelChunkSection[] sections = ((LevelChunk) (Object) this).getSections();
		if (sections.length > 64) return;
		long mask = 0L;
		for (int i = 0; i < sections.length; i++) {
			((RandomTickMask.Section) sections[i]).zenith$setTickOwner(this, i);
			if (sections[i].isRandomlyTicking()) mask |= 1L << i;
		}
		this.zenith$tickMask = mask;
		this.zenith$tickMaskValid = true;
	}

	@Override
	public boolean zenith$tickMaskValid() {
		return this.zenith$tickMaskValid;
	}

	@Override
	public long zenith$tickMask() {
		return this.zenith$tickMask;
	}

	@Override
	public void zenith$setTickBit(int index, boolean ticking) {
		if (ticking) this.zenith$tickMask |= 1L << index;
		else this.zenith$tickMask &= ~(1L << index);
	}
}
