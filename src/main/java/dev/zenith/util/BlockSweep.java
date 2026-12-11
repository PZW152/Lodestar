package dev.zenith.util;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Loop form of vanilla's BlockCollisions iterator (onlySuffocatingBlocks = false): the same positions in the same
 * order (z, then y, then x), the same corner / face / edge rules and the same shape tests, but reading blocks straight
 * from chunk sections, skipping all-air sections and air blocks (collision shape always empty), and with no iterator,
 * lambda or eager query-shape allocation.
 */
public final class BlockSweep {
	private BlockSweep() {
	}

	public interface Sink {
		/** pos is mutable and reused; shape is the block's collision shape already moved to pos. */
		void accept(BlockPos.MutableBlockPos pos, VoxelShape shape);
	}

	private static final RuntimeException FOUND = new RuntimeException(null, null, false, false) {
	};

	/** True if the sweep would report any shape: CollisionGetter.noBlockCollision, negated, stopping at the first. */
	public static boolean any(CollisionGetter getter, CollisionContext context, AABB box) {
		try {
			sweep(getter, context, box, (pos, shape) -> {
				throw FOUND;
			});
			return false;
		} catch (RuntimeException e) {
			if (e == FOUND) return true;
			throw e;
		}
	}

	public static void collectShapes(CollisionGetter getter, CollisionContext context, AABB box, List<VoxelShape> out) {
		sweep(getter, context, box, (pos, shape) -> out.add(shape));
	}

	public static void sweep(CollisionGetter getter, CollisionContext context, AABB box, Sink sink) {
		int x0 = Mth.floor(box.minX - 1.0E-7) - 1;
		int x1 = Mth.floor(box.maxX + 1.0E-7) + 1;
		int y0 = Mth.floor(box.minY - 1.0E-7) - 1;
		int y1 = Mth.floor(box.maxY + 1.0E-7) + 1;
		int z0 = Mth.floor(box.minZ - 1.0E-7) - 1;
		int z1 = Mth.floor(box.maxZ + 1.0E-7) + 1;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		VoxelShape boxShape = null;
		BlockGetter chunk = null;
		int chunkX = Integer.MIN_VALUE, chunkZ = Integer.MIN_VALUE;

		for (int z = z0; z <= z1; z++) {
			int tz = (z == z0 || z == z1) ? 1 : 0;
			for (int y = y0; y <= y1; y++) {
				int tzy = tz + ((y == y0 || y == y1) ? 1 : 0);
				for (int x = x0; x <= x1; x++) {
					int type = tzy + ((x == x0 || x == x1) ? 1 : 0);
					if (type == 3) continue;
					int cx = SectionPos.blockToSectionCoord(x), cz = SectionPos.blockToSectionCoord(z);
					if (cx != chunkX || cz != chunkZ) {
						chunk = getter.getChunkForCollisions(cx, cz);
						chunkX = cx;
						chunkZ = cz;
					}
					if (chunk == null) continue;

					BlockState state;
					if (chunk instanceof LevelChunk levelChunk) {
						int si = levelChunk.getSectionIndex(y);
						LevelChunkSection[] sections = levelChunk.getSections();
						if (si < 0 || si >= sections.length) continue; // air outside the build height
						LevelChunkSection section = sections[si];
						if (section.hasOnlyAir()) continue;
						state = section.getBlockState(x & 15, y & 15, z & 15);
					} else {
						pos.set(x, y, z);
						state = chunk.getBlockState(pos);
					}
					if (state.isAir()) continue;
					if (type == 1 && !state.hasLargeCollisionShape()) continue;
					if (type == 2 && !state.is(Blocks.MOVING_PISTON)) continue;

					pos.set(x, y, z);
					VoxelShape blockShape = context.getCollisionShape(state, getter, pos);
					if (blockShape == Shapes.block()) {
						if (box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) {
							sink.accept(pos, blockShape.move(pos));
						}
					} else if (!blockShape.isEmpty()) {
						if (blockShape.max(Direction.Axis.X) + x <= box.minX || blockShape.min(Direction.Axis.X) + x >= box.maxX
							|| blockShape.max(Direction.Axis.Y) + y <= box.minY || blockShape.min(Direction.Axis.Y) + y >= box.maxY
							|| blockShape.max(Direction.Axis.Z) + z <= box.minZ || blockShape.min(Direction.Axis.Z) + z >= box.maxZ) {
							continue; // no positive-volume overlap: joinIsNotEmpty(AND) would be false
						}
						VoxelShape shape = blockShape.move(pos);
						if (!shape.isEmpty()) {
							if (boxShape == null) boxShape = Shapes.create(box);
							if (Shapes.joinIsNotEmpty(shape, boxShape, BooleanOp.AND)) {
								sink.accept(pos, shape);
							}
						}
					}
				}
			}
		}
	}
}
