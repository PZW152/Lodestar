package dev.lodestar.mixin.entity.collision_skip;

import com.google.common.collect.ImmutableList;
import dev.lodestar.util.BlockSweep;
import dev.lodestar.util.CollidableCount;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * "Is anything in the way?" (CollisionGetter.noCollision), asked every tick by every item on the ground and on every
 * entity move. Two exact shortcuts:
 * <ul>
 * <li>Entity part: only boats, shulkers and happy ghasts (classes overriding canBeCollidedWith) can ever be
 * returned, yet vanilla walks every entity in the area, which in an item pile or a TNT cannon is hundreds of
 * entities per query. Each entity section now counts such entities; if none of the sections vanilla would visit has
 * one, the answer is the empty list without looking at a single entity.</li>
 * <li>Block part: the same block sweep as entity movement (identical order and tests, reading sections directly),
 * stopping at the first hit.</li>
 * </ul>
 */
@Mixin(Level.class)
public abstract class LevelMixin {
	@Shadow
	protected abstract LevelEntityGetter<Entity> getEntities();

	public List<VoxelShape> getEntityCollisions(final @Nullable Entity source, final AABB testArea) {
		if (testArea.getSize() < 1.0E-7) {
			return List.of();
		}
		AABB area = testArea.inflate(1.0E-7);
		LevelEntityGetter<Entity> getter = this.getEntities();
		if (getter instanceof LevelEntityGetterAdapter<Entity> adapter) {
			boolean[] any = new boolean[1];
			((LevelEntityGetterAdapterAccessor<Entity>) adapter).lodestar$sectionStorage().forEachAccessibleNonEmptySection(area, section -> {
				if (((CollidableCount) section).lodestar$collidable() > 0) {
					any[0] = true;
					return net.minecraft.util.Continuation.ABORT;
				}
				return net.minecraft.util.Continuation.CONTINUE;
			});
			// ender dragon parts are never collidable, so the sections are all vanilla could find
			if (!any[0]) {
				if (dev.lodestar.util.Verify.ENABLED) {
					int found = this.lodestar$vanillaEntityCollisions(source, area).size();
					dev.lodestar.util.Verify.check("entity.collision_skip", found == 0, () -> found + " collisions skipped");
				}
				return List.of();
			}
		}
		return this.lodestar$vanillaEntityCollisions(source, area);
	}

	@Unique
	private List<VoxelShape> lodestar$vanillaEntityCollisions(final @Nullable Entity source, final AABB area) {
		Predicate<Entity> canCollide = source == null ? EntitySelector.CAN_BE_COLLIDED_WITH : EntitySelector.NO_SPECTATORS.and(source::canCollideWith);
		List<Entity> collidingEntities = ((Level) (Object) this).getEntities(source, area, canCollide);
		if (collidingEntities.isEmpty()) {
			return List.of();
		}
		ImmutableList.Builder<VoxelShape> shapes = ImmutableList.builderWithExpectedSize(collidingEntities.size());
		for (Entity entity : collidingEntities) {
			shapes.add(Shapes.create(entity.getBoundingBox()));
		}
		return shapes.build();
	}

	public boolean noBlockCollision(final @Nullable Entity entity, final AABB aabb, final boolean alwaysCollideWithFluids) {
		CollisionContext context = alwaysCollideWithFluids
			? (entity == null ? CollisionContext.emptyWithFluidCollisions() : CollisionContext.of(entity, true))
			: (entity == null ? CollisionContext.empty() : CollisionContext.of(entity));
		boolean free = !BlockSweep.any((Level) (Object) this, context, aabb);
		if (dev.lodestar.util.Verify.ENABLED) {
			boolean v = true;
			for (VoxelShape s : ((Level) (Object) this).getBlockCollisionsFromContext(context, aabb)) {
				if (!s.isEmpty()) {
					v = false;
					break;
				}
			}
			boolean vf = v;
			dev.lodestar.util.Verify.check("entity.no_block_collision", vf == free, () -> "vanilla " + vf + " lodestar " + free);
		}
		return free;
	}
}
