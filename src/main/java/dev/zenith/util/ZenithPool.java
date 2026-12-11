package dev.zenith.util;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/**
 * Worker threads for work the server thread waits on (explosion rays and exposure). Separate from the vanilla
 * worker pool so a chunk-generation backlog never delays a tick. The calling thread takes part too.
 */
public final class ZenithPool {
	private static final AtomicInteger IDS = new AtomicInteger();
	public static final int THREADS = Math.max(1, Runtime.getRuntime().availableProcessors() - 2);
	private static final ForkJoinPool POOL = new ForkJoinPool(THREADS, pool -> {
		ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
		t.setName("Zenith Parallel-" + IDS.getAndIncrement());
		t.setDaemon(true);
		return t;
	}, null, false);

	private ZenithPool() {
	}

	/**
	 * Runs body(0..count-1) in parallel and waits; rethrows the first failure. Work is handed out in blocks of
	 * {@code grain} from a shared counter and the calling thread takes blocks too, so a worker that is slow to wake up
	 * only means the others (and the caller) take its share: nobody waits on a sleeping thread. At most
	 * {@code helpers} workers are woken.
	 */
	public static void forEach(int count, int grain, int helpers, IntConsumer body) {
		int blocks = (count + grain - 1) / grain;
		helpers = Math.min(Math.min(helpers, THREADS), blocks - 1);
		if (helpers <= 0) {
			for (int i = 0; i < count; i++) body.accept(i);
			return;
		}
		AtomicInteger next = new AtomicInteger();
		AtomicInteger finished = new AtomicInteger();
		RuntimeException[] failure = new RuntimeException[1];
		Runnable work = () -> {
			int b;
			while ((b = next.getAndIncrement()) < blocks) {
				try {
					for (int i = b * grain, to = Math.min(count, i + grain); i < to; i++) body.accept(i);
				} catch (RuntimeException e) {
					synchronized (failure) {
						if (failure[0] == null) failure[0] = e;
					}
				} finally {
					finished.incrementAndGet();
				}
			}
		};
		for (int h = 0; h < helpers; h++) POOL.execute(work);
		work.run();
		// only blocks already taken by a worker remain; each is short
		while (finished.get() < blocks) Thread.onSpinWait();
		if (failure[0] != null) throw failure[0];
	}
}
