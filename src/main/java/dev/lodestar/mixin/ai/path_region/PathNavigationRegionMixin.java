package dev.lodestar.mixin.ai.path_region;

import java.util.function.Supplier;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * For positions outside loaded chunks, vanilla allocated a brand new EmptyLevelChunk (with a full set of empty
 * sections and palettes) on every single block read during pathfinding. They are immutable, so one per chunk
 * position per region is enough.
 */
@Mixin(PathNavigationRegion.class)
public abstract class PathNavigationRegionMixin {
	@Shadow @Final protected int centerX;
	@Shadow @Final protected int centerZ;
	@Shadow @Final protected ChunkAccess[][] chunks;
	@Shadow @Final protected Level level;
	@Shadow @Final private Supplier<Holder<Biome>> plains;

	@Unique private @Nullable Long2ObjectOpenHashMap<EmptyLevelChunk> lodestar$empty;

	/**
	 * @author Lodestar
	 * @reason reuse empty placeholder chunks
	 */
	@Overwrite
	private ChunkAccess getChunk(final int chunkX, final int chunkZ) {
		int xc = chunkX - this.centerX;
		int zc = chunkZ - this.centerZ;
		if (xc >= 0 && xc < this.chunks.length && zc >= 0 && zc < this.chunks[xc].length) {
			ChunkAccess chunk = this.chunks[xc][zc];
			if (chunk != null) return chunk;
		}
		Long2ObjectOpenHashMap<EmptyLevelChunk> cache = this.lodestar$empty;
		if (cache == null) {
			cache = new Long2ObjectOpenHashMap<>();
			this.lodestar$empty = cache;
		}
		long key = ChunkPos.pack(chunkX, chunkZ);
		EmptyLevelChunk empty = cache.get(key);
		if (empty == null) {
			empty = new EmptyLevelChunk(this.level, new ChunkPos(chunkX, chunkZ), this.plains.get());
			cache.put(key, empty);
		}
		return empty;
	}
}
