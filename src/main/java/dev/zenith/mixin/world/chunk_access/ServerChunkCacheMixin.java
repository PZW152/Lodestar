package dev.zenith.mixin.world.chunk_access;

import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Overwrite;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Level.getBlockState / getChunk on the server thread end up here. Vanilla only has a 4-entry cache; on a miss it
 * builds a chunk future, adds a short-lived ticket and pumps the task queue until the (already completed) future
 * is done. With hundreds of entities spread over many chunks that 4-entry cache misses constantly.
 * For FULL requests we first try getChunkNow (cache + visible holder lookup, no tickets, no futures), as Paper does;
 * a chunk that is already FULL is returned unchanged, anything else falls through to vanilla.
 */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
	@Shadow @Final private Thread mainThread;
	@Shadow @Final private long[] lastChunkPos;
	@Shadow @Final private ChunkStatus[] lastChunkStatus;
	@Shadow @Final private ChunkAccess[] lastChunk;

	@Shadow
	public abstract @Nullable LevelChunk getChunkNow(int x, int z);

	@Shadow @Final private ServerChunkCache.MainThreadExecutor mainThreadProcessor;

	@Shadow
	protected abstract CompletableFuture<ChunkResult<ChunkAccess>> getChunkFutureMainThread(int x, int z, ChunkStatus targetStatus, boolean loadOrGenerate);

	@Shadow
	protected abstract void storeInCache(long pos, @Nullable ChunkAccess chunk, ChunkStatus status);

	/**
	 * @author Zenith
	 * @reason FULL fast path first, and no callback object allocated on one of the hottest calls in the game
	 */
	@Overwrite
	public @Nullable ChunkAccess getChunk(final int x, final int z, final ChunkStatus targetStatus, final boolean loadOrGenerate) {
		if (Thread.currentThread() != this.mainThread) {
			return CompletableFuture.<ChunkAccess>supplyAsync(() -> this.getChunk(x, z, targetStatus, loadOrGenerate), this.mainThreadProcessor).join();
		}
		if (targetStatus == ChunkStatus.FULL) {
			LevelChunk now = this.getChunkNow(x, z);
			if (now != null) return now;
		}

		ProfilerFiller profiler = Profiler.get();
		profiler.incrementCounter("getChunk");
		long pos = ChunkPos.pack(x, z);

		for (int i = 0; i < 4; i++) {
			if (pos == this.lastChunkPos[i] && targetStatus == this.lastChunkStatus[i]) {
				ChunkAccess chunkAccess = this.lastChunk[i];
				if (chunkAccess != null || !loadOrGenerate) {
					return chunkAccess;
				}
			}
		}

		profiler.incrementCounter("getChunkCacheMiss");
		CompletableFuture<ChunkResult<ChunkAccess>> serverFuture = this.getChunkFutureMainThread(x, z, targetStatus, loadOrGenerate);
		this.mainThreadProcessor.managedBlock(serverFuture::isDone);
		ChunkResult<ChunkAccess> chunkResult = serverFuture.join();
		ChunkAccess chunk = chunkResult.orElse(null);
		if (chunk == null && loadOrGenerate) {
			throw new IllegalStateException("Chunk not there when requested: " + chunkResult.getError());
		}

		this.storeInCache(pos, chunk, targetStatus);
		return chunk;
	}
}
