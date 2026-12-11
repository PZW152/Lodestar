package dev.zenith.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * A read-only view of the loaded chunks in a box, for reads from worker threads while the server thread waits (so
 * nothing changes underneath). Answers exactly as ServerLevel would on its own thread; any read outside the box, or
 * one that would need a block entity created, throws {@link Outside} so the caller redoes the work the vanilla way.
 */
public final class ChunkRegion implements BlockGetter {
	public static final class Outside extends RuntimeException {
		static final Outside INSTANCE = new Outside();

		private Outside() {
			super(null, null, false, false);
		}
	}

	private final ServerLevel level;
	private final LevelChunk[] chunks;
	private final int cx0, cz0, w, h;

	private ChunkRegion(ServerLevel level, LevelChunk[] chunks, int cx0, int cz0, int w, int h) {
		this.level = level;
		this.chunks = chunks;
		this.cx0 = cx0;
		this.cz0 = cz0;
		this.w = w;
		this.h = h;
	}

	/** Call on the server thread. Null if any chunk in the box is not loaded (vanilla would load it). */
	public static @Nullable ChunkRegion of(ServerLevel level, double minX, double minZ, double maxX, double maxZ) {
		int cx0 = SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(minX)) , cz0 = SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(minZ));
		int cx1 = SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(maxX)), cz1 = SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(maxZ));
		int w = cx1 - cx0 + 1, h = cz1 - cz0 + 1;
		if (w <= 0 || h <= 0 || (long) w * h > 64) return null;
		LevelChunk[] chunks = new LevelChunk[w * h];
		for (int z = 0; z < h; z++) {
			for (int x = 0; x < w; x++) {
				LevelChunk c = level.getChunkSource().getChunkNow(cx0 + x, cz0 + z);
				if (c == null) return null;
				chunks[z * w + x] = c;
			}
		}
		return new ChunkRegion(level, chunks, cx0, cz0, w, h);
	}

	private LevelChunk chunk(BlockPos pos) {
		int x = SectionPos.blockToSectionCoord(pos.getX()) - this.cx0, z = SectionPos.blockToSectionCoord(pos.getZ()) - this.cz0;
		if (x < 0 || z < 0 || x >= this.w || z >= this.h) throw Outside.INSTANCE;
		return this.chunks[z * this.w + x];
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		if (!this.level.isInValidBounds(pos)) return Blocks.VOID_AIR.defaultBlockState();
		return this.chunk(pos).getBlockState(pos);
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		if (!this.level.isInValidBounds(pos)) return Fluids.EMPTY.defaultFluidState();
		return this.chunk(pos).getFluidState(pos);
	}

	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		if (!this.level.isInValidBounds(pos)) return null;
		LevelChunk chunk = this.chunk(pos);
		// a plain map read; anything vanilla would change on the way (promote a pending block entity, create a
		// missing one, drop a removed one) is left to the server thread
		BlockEntity be = chunk.getBlockEntities().get(pos);
		if (be == null ? chunk.getBlockState(pos).hasBlockEntity() : be.isRemoved()) throw Outside.INSTANCE;
		return be;
	}

	@Override
	public int getHeight() {
		return this.level.getHeight();
	}

	@Override
	public int getMinY() {
		return this.level.getMinY();
	}
}
