package dev.lodestar.mixin.world.chunk_io;

import dev.lodestar.util.ChunkEncoder;
import dev.lodestar.util.EncodedStore;
import dev.lodestar.util.RegionBatch;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Map;
import java.util.SequencedMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.profiling.jfr.JvmProfiler;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.util.thread.PriorityConsecutiveExecutor;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla serializes and deflates every chunk on the IO worker's one thread (a full save of 11k chunks: ~8 s,
 * 98% of it in Deflater). Now:
 * <ul>
 * <li>the first pending stores are encoded ahead on ChunkEncoder.POOL (byte-identical to vanilla), while they stay
 * in pendingWrites, so loads keep seeing the pending data exactly as before;</li>
 * <li>the IO thread writes, in queue order, the head entries whose encoding is done, then commits sync region files
 * once (RegionFileMixin) and only then reports those chunks saved;</li>
 * <li>it never waits for an encoding: if the head is not ready it returns and is rescheduled when it is, so chunk
 * loads (worldgen asks the disk for every new chunk) are never stuck behind compression;</li>
 * <li>a store whose data was replaced is encoded again (identity check); shutdown drains everything blocking
 * before vanilla's shutdown task.</li>
 * </ul>
 */
@Mixin(IOWorker.class)
public abstract class IOWorkerMixin {
	@Shadow @Final private SequencedMap<ChunkPos, Object> pendingWrites;
	@Shadow @Final private RegionFileStorage storage;
	@Shadow @Final private PriorityConsecutiveExecutor consecutiveExecutor;
	@Shadow @Final private static Logger LOGGER;
	@Unique private CompletableFuture<ByteBuffer> lodestar$waitingOn;
	/** Number of synchronize() calls (save-all, quitting, autosave flush) still waiting: encode on all cores. */
	@Unique private final java.util.concurrent.atomic.AtomicInteger lodestar$waiters = new java.util.concurrent.atomic.AtomicInteger();

	@Shadow
	private void tellStorePending() {
		throw new AssertionError();
	}

	@Unique
	private RegionFileAccess lodestar$file(ChunkPos pos) {
		return (RegionFileAccess) (Object) ((RegionFileStorageAccess) (Object) this.storage).lodestar$regionFile(pos);
	}

	/** Start encoding the first pending stores that have none (or one for older data). */
	@Unique
	private void lodestar$prefetch() {
		// in the background, about as many cores as vanilla's single IO thread (generation needs the rest);
		// when someone waits for the writes, all of them
		int budget = this.lodestar$waiters.get() > 0 ? ChunkEncoder.LOOKAHEAD : ChunkEncoder.BACKGROUND_LOOKAHEAD;
		for (Map.Entry<ChunkPos, Object> entry : this.pendingWrites.entrySet()) {
			if (budget-- <= 0) break;
			EncodedStore store = (EncodedStore) entry.getValue();
			CompoundTag data = store.lodestar$data();
			if (data == null || store.lodestar$encoding() != null) continue;
			CompletableFuture<ByteBuffer> encoding;
			if ((Object) this.storage instanceof dev.lodestar.util.LodestarRegionStorage) {
				encoding = CompletableFuture.supplyAsync(() -> {
					try {
						return ByteBuffer.wrap(dev.lodestar.util.LodestarRegionCodec.encode(data));
					} catch (java.io.IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
				}, ChunkEncoder.POOL);
				store.lodestar$setEncoding(data, encoding);
				continue;
			}
			try {
				RegionFileAccess file = this.lodestar$file(entry.getKey());
				encoding = CompletableFuture.supplyAsync(() -> {
					try {
						return ChunkEncoder.encode(data, file.lodestar$version());
					} catch (java.io.IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
				}, ChunkEncoder.POOL);
			} catch (Throwable t) {
				encoding = CompletableFuture.failedFuture(t);
			}
			store.lodestar$setEncoding(data, encoding);
		}
	}

	/** @return whether the head store can be written without waiting */
	@Unique
	private static boolean lodestar$ready(EncodedStore store, boolean blocking) {
		if (store.lodestar$data() == null) return true;
		CompletableFuture<ByteBuffer> encoding = store.lodestar$encoding();
		return encoding != null && (blocking || encoding.isDone());
	}

	@Unique
	private void lodestar$store(boolean blocking) {
		do {
			this.lodestar$prefetch();
			ArrayList<ChunkPos> positions = new ArrayList<>();
			ArrayList<EncodedStore> writes = new ArrayList<>();
			Map.Entry<ChunkPos, Object> head;
			while (positions.size() < 128 && (head = this.pendingWrites.firstEntry()) != null && lodestar$ready((EncodedStore) head.getValue(), blocking)) {
				this.pendingWrites.pollFirstEntry();
				positions.add(head.getKey());
				writes.add((EncodedStore) head.getValue());
			}
			this.lodestar$write(positions, writes);
			head = this.pendingWrites.firstEntry();
			if (head == null) return;
			if (blocking) continue;
			EncodedStore store = (EncodedStore) head.getValue();
			if (lodestar$ready(store, false)) {
				this.tellStorePending();
			} else {
				CompletableFuture<ByteBuffer> encoding = store.lodestar$encoding();
				if (encoding == null) {
					this.tellStorePending(); // cannot happen after prefetch; never leave the queue without a wake-up
				} else if (encoding != this.lodestar$waitingOn) {
					this.lodestar$waitingOn = encoding;
					encoding.whenComplete((r, t) -> this.tellStorePending());
				}
			}
			return;
		} while (true);
	}

	@Unique
	private void lodestar$write(ArrayList<ChunkPos> positions, ArrayList<EncodedStore> writes) {
		int n = positions.size();
		if (n == 0) return;
		Throwable[] failures = new Throwable[n];
		ArrayList<RegionBatch.Member> batch = RegionBatch.begin();
		Throwable commitFailure = null;
		try {
			for (int i = 0; i < n; i++) {
				ChunkPos pos = positions.get(i);
				EncodedStore write = writes.get(i);
				try {
					if (write.lodestar$data() == null) {
						this.storage.write(pos, null);
					} else {
						ByteBuffer bytes = write.lodestar$encoding().join();
						if ((Object) this.storage instanceof dev.lodestar.util.LodestarRegionStorage zr) {
							zr.lodestar$writeRecord(pos, bytes.array());
							write.lodestar$setEncoding(null, null);
							continue;
						}
						RegionFileAccess file = this.lodestar$file(pos);
						JvmProfiler.INSTANCE.onRegionFileWrite(file.lodestar$info(), pos, file.lodestar$version(), bytes.remaining() - 5 + 1);
						file.lodestar$write(pos, bytes);
					}
				} catch (Throwable t) {
					failures[i] = t;
				}
				write.lodestar$setEncoding(null, null);
			}
		} finally {
			RegionBatch.end();
			for (RegionBatch.Member member : batch) {
				try {
					member.lodestar$commit();
				} catch (Throwable t) {
					LOGGER.error("Failed to commit region file", t);
					commitFailure = t;
				}
			}
		}
		for (int i = 0; i < n; i++) {
			Throwable failure = failures[i] != null ? failures[i] : commitFailure;
			if (failure == null) {
				writes.get(i).lodestar$result().complete(null);
			} else {
				LOGGER.error("Failed to store chunk {}", positions.get(i), failure);
				writes.get(i).lodestar$result().completeExceptionally(failure);
			}
		}
	}

	/**
	 * @author Lodestar
	 * @reason parallel encoding ahead, batched durable stores, see class comment
	 */
	@Overwrite
	private void storePendingChunk() {
		try {
			this.lodestar$store(false);
		} catch (Throwable t) {
			LOGGER.error("Lodestar: chunk writer failed", t);
		}
	}

	@Inject(method = "synchronize", at = @At("HEAD"))
	private void lodestar$urgent(boolean flush, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		this.lodestar$waiters.incrementAndGet();
		this.tellStorePending(); // start encoding ahead at full width now
	}

	@Inject(method = "synchronize", at = @At("RETURN"))
	private void lodestar$urgentDone(boolean flush, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		CompletableFuture<Void> f = cir.getReturnValue();
		f.whenComplete((r, t) -> this.lodestar$waiters.decrementAndGet());
		// watchdog: a save that waits more than 20 s gets the queue state logged and the writer woken again
		CompletableFuture.delayedExecutor(20, java.util.concurrent.TimeUnit.SECONDS).execute(() -> {
			if (f.isDone()) return;
			this.lodestar$waitingOn = null;
			this.consecutiveExecutor.schedule(new net.minecraft.util.thread.StrictQueue.RunnableWithPriority(0, () -> {
				StringBuilder b = new StringBuilder("Lodestar: chunk save waited 20 s, waking the writer again. pending=" + this.pendingWrites.size());
				int n = 0;
				for (Map.Entry<ChunkPos, Object> e : this.pendingWrites.entrySet()) {
					EncodedStore st = (EncodedStore) e.getValue();
					CompletableFuture<ByteBuffer> enc = st.lodestar$encoding();
					b.append("\n  ").append(e.getKey()).append(" data=").append(st.lodestar$data() != null).append(" encoding=").append(enc == null ? "none" : enc.isDone() ? "done" : "running");
					if (++n >= 5) break;
				}
				LOGGER.warn(b.toString());
			}));
			this.tellStorePending();
		});
	}

	@Inject(method = "waitForShutdown", at = @At("HEAD"))
	private void lodestar$drainBeforeShutdown(CallbackInfo ci) {
		this.consecutiveExecutor.scheduleWithResult(1, future -> {
			this.lodestar$store(true);
			future.complete(null);
		}).join();
	}
}
