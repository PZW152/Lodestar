package dev.zenith.mixin.ai.path_neighbors;

import dev.zenith.util.PathTypes;
import dev.zenith.util.SectionPathFlags;
import dev.zenith.util.TagGeneration;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lazily computed per-section flag: "no palette entry is water, lava, fire, a damaging or damage-cautious block".
 * The palette may still list states that were overwritten, so the flag is conservative (never wrongly true).
 * Any block change or network read clears it.
 */
@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionMixin implements SectionPathFlags {
	@Unique private static final Predicate<BlockState> ZENITH$HAZARD = state -> PathTypes.affectsNeighbours(PathTypes.of(state));

	/** (tagGeneration &lt;&lt; 2) | 1 = clean, | 2 = has hazards; 0 = unknown. */
	@Unique private volatile int zenith$pathFlag;

	@Shadow
	public abstract boolean maybeHas(Predicate<BlockState> predicate);

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("TAIL"))
	private void zenith$invalidateOnSet(CallbackInfoReturnable<BlockState> cir) {
		this.zenith$pathFlag = 0;
	}

	@Inject(method = "read", at = @At("TAIL"))
	private void zenith$invalidateOnRead(CallbackInfo ci) {
		this.zenith$pathFlag = 0;
	}

	@Override
	public boolean zenith$hasNoPathNeighbourHazards() {
		int gen = TagGeneration.get() & 0x3FFFFFFF;
		int flag = this.zenith$pathFlag;
		if (flag == 0 || (flag >>> 2) != gen) {
			flag = (gen << 2) | (this.maybeHas(ZENITH$HAZARD) ? 2 : 1);
			this.zenith$pathFlag = flag;
		}
		return (flag & 3) == 1;
	}
}
