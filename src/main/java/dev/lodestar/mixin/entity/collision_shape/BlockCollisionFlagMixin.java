package dev.lodestar.mixin.entity.collision_shape;

import dev.lodestar.util.CollisionShapeInfo;
import dev.lodestar.util.ContextCollisionFlag;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockBehaviour.class)
public abstract class BlockCollisionFlagMixin implements ContextCollisionFlag {
	/** 0 = not computed, 1 = default (context-free) collision shape, 2 = custom. */
	@Unique private byte lodestar$contextCollision;

	@Override
	public boolean lodestar$hasCustomContextCollision() {
		byte f = this.lodestar$contextCollision;
		if (f == 0) {
			f = CollisionShapeInfo.overridesContextCollision(this.getClass()) ? (byte) 2 : (byte) 1;
			this.lodestar$contextCollision = f;
		}
		return f == 2;
	}

	@Shadow
	protected abstract net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context);

	@Override
	public net.minecraft.world.phys.shapes.VoxelShape lodestar$collisionShape(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
		return this.getCollisionShape(state, level, pos, context);
	}
}
