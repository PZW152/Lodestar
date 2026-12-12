package dev.lodestar.mixin.ai.pathtype;

import dev.lodestar.util.PathTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * The static path type of a position depends only on its BlockState and on block/fluid tags, yet vanilla
 * re-evaluates ~10 tag lookups for every node the pathfinder touches. We memoize the result on the BlockState,
 * keyed by the tag generation so that datapack reloads invalidate it (see {@link PathTypes}).
 */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin {
	/**
	 * @author Lodestar
	 * @reason per-BlockState memoization of a pure function of (state, tags)
	 */
	@Overwrite
	protected static PathType getPathTypeFromState(final BlockGetter level, final BlockPos pos) {
		return PathTypes.of(level.getBlockState(pos));
	}
}
