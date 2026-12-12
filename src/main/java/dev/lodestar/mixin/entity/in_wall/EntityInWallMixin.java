package dev.lodestar.mixin.entity.in_wall;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Every living entity checks "am I suffocating" every tick through a BlockPos Stream with a capturing lambda and
 * a fresh eye-box VoxelShape per block. Same test as a plain loop with one mutable position and the eye shape
 * built once, only if some block actually needs the exact test. anyMatch's result does not depend on order.
 */
@Mixin(Entity.class)
public abstract class EntityInWallMixin {
	@Shadow public boolean noPhysics;
	@Shadow private EntityDimensions dimensions;

	@Shadow
	public abstract Vec3 getEyePosition();

	@Shadow
	public abstract Level level();

	/**
	 * @author Lodestar
	 * @reason allocation-free loop
	 */
	@Overwrite
	public boolean isInWall() {
		if (this.noPhysics) {
			return false;
		}
		float checkWidth = this.dimensions.width() * 0.8F;
		AABB eyeBb = AABB.ofSize(this.getEyePosition(), checkWidth, 1.0E-6, checkWidth);
		Level level = this.level();
		int x0 = Mth.floor(eyeBb.minX), y0 = Mth.floor(eyeBb.minY), z0 = Mth.floor(eyeBb.minZ);
		int x1 = Mth.floor(eyeBb.maxX), y1 = Mth.floor(eyeBb.maxY), z1 = Mth.floor(eyeBb.maxZ);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		VoxelShape eyeShape = null;
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					pos.set(x, y, z);
					BlockState state = level.getBlockState(pos);
					if (!state.isAir() && state.isSuffocating(level, pos)) {
						if (eyeShape == null) eyeShape = Shapes.create(eyeBb);
						if (Shapes.joinIsNotEmpty(state.getCollisionShape(level, pos).move(pos), eyeShape, BooleanOp.AND)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}
}
