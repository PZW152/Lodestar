package dev.lodestar.util;

import dev.lodestar.Lodestar;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import net.minecraft.world.level.ChunkPos;

/**
 * Runs the FEATURES step of different chunks in parallel. Vanilla runs it inline on the single "worldgen"
 * consecutive executor, which makes it the bottleneck of chunk generation (that thread ~95% busy, the worldgen
 * pool ~2/3 idle). A FEATURES task reads and writes only the 3x3 chunks around its centre (blockStateWriteRadius
 * 1, TERRAIN requirement radius 1; structure starts at radius 8 are final by then), so two tasks whose centres are at
 * least 3 chunks apart touch disjoint chunks; closer ones wait for each other here, exactly as they would have been
 * serialized before. Everything else about scheduling stays on the vanilla executor.
 */
public final class FeatureScheduler {
	private static final int CONFLICT = 2; // centres within this Chebyshev distance share a chunk of their 3x3 areas

	private final Executor executor;
	private final LongOpenHashSet running = new LongOpenHashSet();
	private final ArrayDeque<Job> waiting = new ArrayDeque<>();

	public FeatureScheduler(Executor executor) {
		this.executor = executor;
	}

	private record Job(int x, int z, Supplier<Object> work, CompletableFuture<Object> result) {
	}

	@SuppressWarnings("unchecked")
	public <T> CompletableFuture<T> submit(ChunkPos pos, Supplier<T> work) {
		Job job = new Job(pos.x(), pos.z(), (Supplier<Object>) work, new CompletableFuture<>());
		boolean start;
		synchronized (this) {
			start = this.tryAcquire(job);
			if (!start) this.waiting.add(job);
		}
		if (start) this.dispatch(job);
		return (CompletableFuture<T>) job.result;
	}

	private boolean tryAcquire(Job job) {
		for (int dx = -CONFLICT; dx <= CONFLICT; dx++) {
			for (int dz = -CONFLICT; dz <= CONFLICT; dz++) {
				if (this.running.contains(ChunkPos.pack(job.x + dx, job.z + dz))) return false;
			}
		}
		this.running.add(ChunkPos.pack(job.x, job.z));
		return true;
	}

	private void dispatch(Job job) {
		try {
			this.executor.execute(() -> this.run(job));
		} catch (Throwable t) { // executor shut down: run here rather than lose the chunk
			this.run(job);
		}
	}

	private void run(Job job) {
		Object value = null;
		Throwable failure = null;
		try {
			value = job.work.get();
		} catch (Throwable t) {
			failure = t;
			Lodestar.LOGGER.error("Feature generation failed for chunk [{}, {}]", job.x, job.z, t);
		}
		ArrayList<Job> ready = new ArrayList<>();
		synchronized (this) {
			this.running.remove(ChunkPos.pack(job.x, job.z));
			for (Iterator<Job> it = this.waiting.iterator(); it.hasNext(); ) {
				Job next = it.next();
				if (this.tryAcquire(next)) {
					it.remove();
					ready.add(next);
				}
			}
		}
		for (Job next : ready) this.dispatch(next);
		if (failure == null) {
			job.result.complete(value);
		} else {
			job.result.completeExceptionally(failure);
		}
	}
}
