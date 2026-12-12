package dev.lodestar.mixin.world.load_counter;

import java.util.List;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLoadCounter;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Opening a world (and joining one: the "loading terrain" screen) waits until every chunk kept loaded by a ticket
 * is ready, polling "how many are still pending" twice per 10 ms wait. Each poll walks every pending chunk holder;
 * with thousands of force-loaded chunks the polling took 93% of the server thread, which is the same thread that
 * has to finish those chunks, so the more chunks a world kept loaded the slower each one got (7,056 force-loaded
 * chunks: 194 s in vanilla). The pending set is now recounted at most every 50 ms; in between the last count is
 * returned. Progress shows the same numbers, at most 50 ms later; loading finishes when it did before (plus at
 * most 50 ms).
 */
@Mixin(ChunkLoadCounter.class)
public abstract class ChunkLoadCounterMixin {
	@Shadow @Final private List<ChunkHolder> pendingChunks;
	@Unique private long lodestar$lastScan;
	@Unique private int lodestar$lastCount = -1;

	/**
	 * @author Lodestar
	 * @reason rate-limit the full rescan, see class comment
	 */
	@Overwrite
	public int pendingChunks() {
		long now = System.nanoTime();
		if (this.lodestar$lastCount < 0 || this.lodestar$lastCount == 0 || now - this.lodestar$lastScan >= 50_000_000L) {
			this.pendingChunks.removeIf(chunkHolder -> chunkHolder.getLatestStatus() == ChunkStatus.FULL);
			this.lodestar$lastCount = this.pendingChunks.size();
			this.lodestar$lastScan = System.nanoTime();
		}
		return this.lodestar$lastCount;
	}
}
