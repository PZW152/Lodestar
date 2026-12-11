package dev.zenith.mixin.ai.path_neighbors;

import dev.zenith.util.SectionPathFlags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * checkNeighbourBlocks reads the 24 blocks around every walkable path node looking for water, lava, fire or
 * damaging blocks. When the whole 3x3x3 neighbourhood lies inside one chunk section and that section contains
 * none of those block states at all, the answer is known to be the input type, so the 24 reads are skipped.
 */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorNeighbourMixin {
	@Inject(method = "checkNeighbourBlocks", at = @At("HEAD"), cancellable = true)
	private static void zenith$skipCleanSections(PathfindingContext context, int x, int y, int z, PathType blockPathType, CallbackInfoReturnable<PathType> cir) {
		int lx = x & 15, ly = y & 15, lz = z & 15;
		if (lx == 0 || lx == 15 || ly == 0 || ly == 15 || lz == 0 || lz == 15) return;
		BlockGetter getter = context.level().getChunkForCollisions(x >> 4, z >> 4);
		if (!(getter instanceof LevelChunk chunk) || getter instanceof EmptyLevelChunk) return;
		int index = chunk.getSectionIndex(y);
		if (index < 0 || index >= chunk.getSectionsCount()) return;
		LevelChunkSection section = chunk.getSection(index);
		if (((SectionPathFlags) section).zenith$hasNoPathNeighbourHazards()) {
			if (dev.zenith.util.Verify.ENABLED) {
				PathType v = zenith$vanilla(context, x, y, z, blockPathType);
				dev.zenith.util.Verify.check("path_neighbors", v == blockPathType, () -> "at " + x + "," + y + "," + z + " vanilla=" + v + " zenith=" + blockPathType);
			}
			cir.setReturnValue(blockPathType);
		}
	}

	private static PathType zenith$vanilla(PathfindingContext context, int x, int y, int z, PathType blockPathType) {
		for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
			if (dx != 0 || dz != 0) {
				PathType t = context.getPathTypeFromState(x + dx, y + dy, z + dz);
				if (t == PathType.DAMAGING) return PathType.DAMAGING_IN_NEIGHBOR;
				if (t == PathType.FIRE || t == PathType.LAVA) return PathType.FIRE_IN_NEIGHBOR;
				if (t == PathType.WATER) return PathType.WATER_BORDER;
				if (t == PathType.DAMAGE_CAUTIOUS) return PathType.DAMAGE_CAUTIOUS;
			}
		}
		return blockPathType;
	}
}
