package dev.lodestar.util;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;

/** Memoized static path type of a BlockState (vanilla WalkNodeEvaluator.getPathTypeFromState), invalidated by tag reloads. */
public final class PathTypes {
	private static final PathType[] TYPES = PathType.values();

	private PathTypes() {
	}

	public static PathType of(BlockState state) {
		if (!(state instanceof PathTypeHolder holder)) return compute(state); // ai.pathtype off: no per-state slot
		int packed = holder.lodestar$getPackedPathType();
		int gen = TagGeneration.get() & 0xFFFFFF;
		if (packed != 0 && (packed >>> 8) == gen) {
			return TYPES[(packed & 0xFF) - 1];
		}
		PathType type = compute(state);
		holder.lodestar$setPackedPathType((gen << 8) | (type.ordinal() + 1));
		return type;
	}

	/** True for the types WalkNodeEvaluator.checkNeighbourBlocks reacts to. */
	public static boolean affectsNeighbours(PathType type) {
		return type == PathType.DAMAGING || type == PathType.FIRE || type == PathType.LAVA || type == PathType.WATER || type == PathType.DAMAGE_CAUTIOUS;
	}

	/** Verbatim vanilla logic of WalkNodeEvaluator.getPathTypeFromState after the block state lookup. */
	public static PathType compute(final BlockState blockState) {
		Block block = blockState.getBlock();
		for (PathType pathType : TYPES) {
			if (pathType.isForState(blockState)) {
				return pathType;
			}
		}
		FluidState fluidState = blockState.getFluidState();
		if (fluidState.is(FluidTags.LAVA)) {
			return PathType.LAVA;
		}
		if (NodeEvaluator.isBurningBlock(blockState)) {
			return PathType.FIRE;
		}
		if (block instanceof DoorBlock door) {
			if (blockState.getValue(DoorBlock.OPEN)) {
				return PathType.DOOR_OPEN;
			}
			return door.type().canOpenByHand() ? PathType.DOOR_WOOD_CLOSED : PathType.DOOR_IRON_CLOSED;
		}
		if (!blockState.is(BlockTags.FENCES) && !blockState.is(BlockTags.WALLS)
			&& (!(block instanceof FenceGateBlock) || blockState.getValue(FenceGateBlock.OPEN))) {
			if (!blockState.isPathfindable(PathComputationType.LAND)) {
				return PathType.BLOCKED;
			}
			return fluidState.is(FluidTags.WATER) ? PathType.WATER : PathType.OPEN;
		}
		return PathType.FENCE;
	}
}
