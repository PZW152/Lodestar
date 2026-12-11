package dev.zenith.mixin.entity.collisions;

import dev.zenith.util.BlockSweep;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Collider collection for every entity move and step-up check. Vanilla wraps the block sweep in a lazily
 * evaluated iterator (AbstractIterator + BiFunction + Cursor3D), copies it into an ImmutableList builder that
 * regrows, and reads every block through LevelChunk.getBlockState even when the whole 16x16x16 section is air.
 * This sweep visits the same positions in the same order with the same tests, reads blocks straight from the
 * chunk sections, skips all-air sections and air blocks (whose collision shape is always empty), and fills a
 * single ArrayList.
 */
@Mixin(Entity.class)
public abstract class EntityCollidersMixin {
	/**
	 * @author Zenith
	 * @reason direct block sweep, see class comment
	 */
	@Overwrite
	private static List<VoxelShape> collectCollidersIgnoringWorldBorder(
		final @Nullable Entity source, final Level level, final List<VoxelShape> entityColliders, final AABB boundingBox
	) {
		ArrayList<VoxelShape> colliders = new ArrayList<>(entityColliders.size() + 8);
		if (!entityColliders.isEmpty()) {
			colliders.addAll(entityColliders);
		}

		WorldBorder worldBorder = level.getWorldBorder();
		if (source != null && worldBorder.isInsideCloseToBorder(source, boundingBox)) {
			colliders.add(worldBorder.getCollisionShape());
		}

		int before = colliders.size();
		BlockSweep.collectShapes(level, source == null ? CollisionContext.empty() : CollisionContext.of(source), boundingBox, colliders);
		if (dev.zenith.util.Verify.ENABLED) zenith$verify(level, source, boundingBox, colliders.subList(before, colliders.size()));
		return colliders;
	}

	/**
	 * @author Zenith
	 * @reason direct block sweep, see class comment
	 */
	@Overwrite
	private static List<VoxelShape> collectCollidersIgnoringWorldBorder(
		final CollisionContext source, final Level level, final List<VoxelShape> entityColliders, final AABB boundingBox
	) {
		ArrayList<VoxelShape> colliders = new ArrayList<>(entityColliders.size() + 8);
		if (!entityColliders.isEmpty()) {
			colliders.addAll(entityColliders);
		}

		BlockSweep.collectShapes(level, source, boundingBox, colliders);
		return colliders;
	}

	@Unique
	private static void zenith$verify(Level level, @Nullable Entity source, AABB box, List<VoxelShape> ours) {
		List<VoxelShape> vanilla = new ArrayList<>();
		level.getBlockCollisions(source, box).forEach(vanilla::add);
		boolean same = vanilla.size() == ours.size();
		for (int i = 0; same && i < vanilla.size(); i++) {
			same = vanilla.get(i).bounds().equals(ours.get(i).bounds())
				&& !Shapes.joinIsNotEmpty(vanilla.get(i), ours.get(i), BooleanOp.NOT_SAME);
		}
		dev.zenith.util.Verify.check("entity.collisions", same, () -> "box " + box + " vanilla=" + vanilla.size() + " zenith=" + ours.size());
	}

	@Shadow public Optional<BlockPos> mainSupportingBlockPos;

	@Shadow
	public abstract Level level();

	@Shadow
	public abstract AABB getBoundingBox();

	/**
	 * A mob that stands still is still moved by gravity every tick: vanilla queries the entities around it, sweeps
	 * every block around its box and resolves the Y axis against all of them, only to get 0. When the movement is
	 * straight down and the block it already stands on stops it completely, the answer is 0 whatever else is around
	 * (Shapes.collide can only shrink the distance and returns 0 once it is below 1e-7; X and Z are 0 so no step-up),
	 * so it is returned right away.
	 */
	@Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
	private void zenith$restingFastPath(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
		if (movement.x != 0.0 || movement.z != 0.0 || !(movement.y < 0.0) || this.mainSupportingBlockPos.isEmpty()) return;
		BlockPos support = this.mainSupportingBlockPos.get();
		Level level = this.level();
		BlockGetter chunk = level.getChunkForCollisions(SectionPos.blockToSectionCoord(support.getX()), SectionPos.blockToSectionCoord(support.getZ()));
		if (chunk == null) return;
		BlockState state = chunk.getBlockState(support);
		if (state.isAir()) return;
		Entity self = (Entity) (Object) this;
		VoxelShape shape = CollisionContext.of(self).getCollisionShape(state, level, support);
		if (shape.isEmpty()) return;
		AABB box = this.getBoundingBox();
		if (shape.move(support).collide(Direction.Axis.Y, box, movement.y) != 0.0) return;
		if (dev.zenith.util.Verify.ENABLED) {
			Vec3 vanilla = Entity.collideBoundingBox(self, movement, box, level,
				level.getEntityCollisions(self, box.expandTowards(movement).expandTowards(0.0, self.maxUpStep(), 0.0)));
			dev.zenith.util.Verify.check("entity.resting", vanilla.x == 0.0 && vanilla.y == 0.0 && vanilla.z == 0.0, () -> "vanilla=" + vanilla);
		}
		cir.setReturnValue(Vec3.ZERO);
	}
}
