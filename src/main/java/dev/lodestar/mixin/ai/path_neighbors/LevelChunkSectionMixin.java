package dev.lodestar.mixin.ai.path_neighbors;

import dev.lodestar.util.PathTypes;
import dev.lodestar.util.SectionPathFlags;
import dev.lodestar.util.TagGeneration;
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
	@Unique private static final Predicate<BlockState> LODESTAR$HAZARD = state -> PathTypes.affectsNeighbours(PathTypes.of(state));

	/** (tagGeneration &lt;&lt; 2) | 1 = clean, | 2 = has hazards; 0 = unknown. */
	@Unique private volatile int lodestar$pathFlag;

	@Shadow
	public abstract boolean maybeHas(Predicate<BlockState> predicate);

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("TAIL"))
	private void lodestar$invalidateOnSet(CallbackInfoReturnable<BlockState> cir) {
		this.lodestar$pathFlag = 0;
	}

	@Inject(method = "read", at = @At("TAIL"))
	private void lodestar$invalidateOnRead(CallbackInfo ci) {
		this.lodestar$pathFlag = 0;
	}

	@Override
	public boolean lodestar$hasNoPathNeighbourHazards() {
		int gen = TagGeneration.get() & 0x3FFFFFFF;
		int flag = this.lodestar$pathFlag;
		if (flag == 0 || (flag >>> 2) != gen) {
			flag = (gen << 2) | (this.maybeHas(LODESTAR$HAZARD) ? 2 : 1);
			this.lodestar$pathFlag = flag;
		}
		return (flag & 3) == 1;
	}
}
