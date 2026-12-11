package dev.zenith.util;

/** Implemented by BlockBehaviour via mixin. */
public interface ContextCollisionFlag {
	boolean zenith$hasCustomContextCollision();

	/** Calls the block's protected context-aware collision shape method. */
	net.minecraft.world.phys.shapes.VoxelShape zenith$collisionShape(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context);
}
