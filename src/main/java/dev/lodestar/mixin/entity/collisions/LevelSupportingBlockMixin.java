package dev.lodestar.mixin.entity.collisions;

import dev.lodestar.util.BlockSweep;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Every entity on the ground looks up the block it stands on after every move. Vanilla does that through the
 * BlockCollisions iterator; this uses the direct sweep. The pick (closest to the entity, ties broken by the
 * larger BlockPos) does not depend on visiting order, and the candidate positions are the same.
 */
@Mixin(Level.class)
public abstract class LevelSupportingBlockMixin implements CollisionGetter {
	@Override
	public Optional<BlockPos> findSupportingBlock(final Entity source, final AABB box) {
		final Vec3 at = source.position();
		final BlockPos.MutableBlockPos best = new BlockPos.MutableBlockPos();
		final double[] bestDistance = {Double.MAX_VALUE};
		final boolean[] found = {false};
		BlockSweep.sweep(this, CollisionContext.of(source), box, (pos, shape) -> {
			double distance = pos.distToCenterSqr(at);
			if (distance < bestDistance[0] || distance == bestDistance[0] && (!found[0] || best.compareTo(pos) < 0)) {
				best.set(pos);
				bestDistance[0] = distance;
				found[0] = true;
			}
		});
		Optional<BlockPos> result = found[0] ? Optional.of(best.immutable()) : Optional.empty();
		if (dev.lodestar.util.Verify.ENABLED) {
			Optional<BlockPos> vanilla = CollisionGetter.super.findSupportingBlock(source, box);
			dev.lodestar.util.Verify.check("entity.supporting_block", vanilla.equals(result), () -> "vanilla=" + vanilla + " lodestar=" + result);
		}
		return result;
	}
}
