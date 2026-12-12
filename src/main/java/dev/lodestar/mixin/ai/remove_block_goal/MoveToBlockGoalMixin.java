package dev.lodestar.mixin.ai.remove_block_goal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zombies (and every other RemoveBlockGoal user) scan ~15,000 block positions every 5-10 seconds looking for
 * turtle eggs. A position can only match if its block is the target block, so if no chunk section covering the
 * search volume has that block in its palette, the scan is guaranteed to find nothing and is skipped.
 * Palettes may list stale states, so this check can only ever let the full vanilla scan run, never skip a hit.
 */
@Mixin(MoveToBlockGoal.class)
public abstract class MoveToBlockGoalMixin {
	@Shadow @Final protected PathfinderMob mob;
	@Shadow @Final private int searchRange;
	@Shadow @Final private int verticalSearchRange;

	@Inject(method = "findNearestBlock", at = @At("HEAD"), cancellable = true)
	private void lodestar$skipImpossibleSearch(CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof RemoveBlockGoal)) return;
		Block target = ((RemoveBlockGoalAccessor) this).lodestar$blockToRemove();
		Level level = this.mob.level();
		BlockPos center = this.mob.blockPosition();
		int h = this.searchRange - 1;
		int v = Math.abs(this.verticalSearchRange) + 1;
		int minY = Math.max(center.getY() - v - 1, level.getMinY());
		int maxY = Math.min(center.getY() + v, level.getMaxY());
		if (minY > maxY) return;
		for (int cx = (center.getX() - h) >> 4; cx <= (center.getX() + h) >> 4; cx++) {
			for (int cz = (center.getZ() - h) >> 4; cz <= (center.getZ() + h) >> 4; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) continue; // vanilla isValidTarget rejects unloaded chunks too
				for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
					int index = chunk.getSectionIndexFromSectionY(sy);
					if (index < 0 || index >= chunk.getSectionsCount()) continue;
					LevelChunkSection section = chunk.getSection(index);
					if (!section.hasOnlyAir() && section.maybeHas(state -> state.is(target))) {
						return; // might exist: run the vanilla scan
					}
				}
			}
		}
		cir.setReturnValue(false);
	}
}
