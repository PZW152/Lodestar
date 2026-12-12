package dev.lodestar.mixin.entity.collisions;

import com.google.common.collect.AbstractIterator;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Cursor3D;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Block collision iterator, used by every entity movement, step-up check and supporting-block lookup.
 * <ul>
 * <li>The query box is only turned into a VoxelShape when a non-cube block actually needs the exact test
 * (vanilla builds it eagerly in the constructor, usually for nothing).</li>
 * <li>Non-cube shapes whose bounds cannot overlap the box are rejected before allocating the moved shape;
 * vanilla's joinIsNotEmpty(AND) returns false for exactly these cases.</li>
 * </ul>
 */
@Mixin(BlockCollisions.class)
public abstract class BlockCollisionsMixin<T> extends AbstractIterator<T> {
	@Shadow @Final private AABB box;
	@Shadow @Final private CollisionContext context;
	@Shadow @Final private Cursor3D cursor;
	@Shadow @Final private BlockPos.MutableBlockPos pos;
	@Shadow @Final private CollisionGetter collisionGetter;
	@Shadow @Final private boolean onlySuffocatingBlocks;
	@Shadow @Final private BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider;

	@Unique private @Nullable VoxelShape lodestar$entityShape;

	@Shadow
	private @Nullable BlockGetter getChunk(int x, int z) {
		throw new AssertionError();
	}

	@Redirect(
		method = "<init>(Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/AABB;ZLjava/util/function/BiFunction;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;create(Lnet/minecraft/world/phys/AABB;)Lnet/minecraft/world/phys/shapes/VoxelShape;")
	)
	private VoxelShape lodestar$deferEntityShape(AABB box) {
		return null; // built lazily in lodestar$entityShape()
	}

	@Unique
	private VoxelShape lodestar$entityShape() {
		VoxelShape s = this.lodestar$entityShape;
		if (s == null) {
			s = Shapes.create(this.box);
			this.lodestar$entityShape = s;
		}
		return s;
	}

	/**
	 * @author Lodestar
	 * @reason lazy query shape + bounds rejection before allocating moved shapes; same results, same order
	 */
	@Overwrite
	@Override
	protected T computeNext() {
		final AABB box = this.box;
		while (this.cursor.advance()) {
			int x = this.cursor.nextX();
			int y = this.cursor.nextY();
			int z = this.cursor.nextZ();
			int cursorFaceType = this.cursor.getNextType();
			if (cursorFaceType == 3) continue;
			BlockGetter chunk = this.getChunk(x, z);
			if (chunk == null) continue;
			this.pos.set(x, y, z);
			BlockState blockState = chunk.getBlockState(this.pos);
			if ((!this.onlySuffocatingBlocks || blockState.isSuffocating(chunk, this.pos))
				&& (cursorFaceType != 1 || blockState.hasLargeCollisionShape())
				&& (cursorFaceType != 2 || blockState.is(Blocks.MOVING_PISTON))) {
				VoxelShape blockShape = this.context.getCollisionShape(blockState, this.collisionGetter, this.pos);
				if (blockShape == Shapes.block()) {
					if (box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) {
						return this.resultProvider.apply(this.pos, blockShape.move(this.pos));
					}
				} else if (!blockShape.isEmpty()) {
					if (blockShape.max(Direction.Axis.X) + x <= box.minX || blockShape.min(Direction.Axis.X) + x >= box.maxX
						|| blockShape.max(Direction.Axis.Y) + y <= box.minY || blockShape.min(Direction.Axis.Y) + y >= box.maxY
						|| blockShape.max(Direction.Axis.Z) + z <= box.minZ || blockShape.min(Direction.Axis.Z) + z >= box.maxZ) {
						continue; // no positive-volume overlap possible: joinIsNotEmpty(AND) would be false
					}
					VoxelShape shape = blockShape.move(this.pos);
					if (!shape.isEmpty() && Shapes.joinIsNotEmpty(shape, this.lodestar$entityShape(), BooleanOp.AND)) {
						return this.resultProvider.apply(this.pos, shape);
					}
				}
			}
		}
		return this.endOfData();
	}
}
