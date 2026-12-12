package dev.lodestar.client.util;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.world.entity.Entity;

/**
 * Runs the entity occlusion raycasts on a background thread, the way the Entity Culling mod does, so the render
 * thread only reads the last result and queues a refresh. Results are computed from the camera position of the
 * current camera epoch (the camera is within 0.5 blocks of it). A result can lag by the time the worker needs to
 * get to the entity, normally well under one frame. Any failure while reading the world off-thread (a chunk being
 * replaced, a palette being resized) counts as visible.
 */
public final class OcclusionWorker {
	private static final ConcurrentLinkedQueue<Entity> QUEUE = new ConcurrentLinkedQueue<>();
	private static volatile Thread thread;
	private static volatile double camX, camY, camZ;
	private static volatile int epoch;

	private OcclusionWorker() {
	}

	/** Render thread: the camera position that results for this epoch are computed from. */
	public static void camera(double x, double y, double z, int newEpoch) {
		camX = x;
		camY = y;
		camZ = z;
		epoch = newEpoch;
	}

	/** Render thread only. */
	public static void request(Entity entity, EntityVisCache cache) {
		if (cache.lodestar$visQueued()) return;
		cache.lodestar$setVisQueued(true);
		QUEUE.add(entity);
		Thread t = thread;
		if (t == null) t = start();
		LockSupport.unpark(t);
	}

	private static synchronized Thread start() {
		Thread t = thread;
		if (t == null) {
			t = new Thread(OcclusionWorker::run, "Lodestar Entity Culling");
			t.setDaemon(true);
			t.setPriority(Thread.NORM_PRIORITY - 1);
			t.start();
			thread = t;
		}
		return t;
	}

	private static void run() {
		while (true) {
			Entity entity = QUEUE.poll();
			if (entity == null) {
				RayOcclusion.resetCache(); // never keep a chunk reference across idle periods
				LockSupport.park();
				continue;
			}
			EntityVisCache cache = (EntityVisCache) entity;
			cache.lodestar$setVisQueued(false);
			int e = epoch;
			double x = camX, y = camY, z = camZ;
			boolean occluded;
			try {
				occluded = !entity.isRemoved() && RayOcclusion.occluded(entity.level(), x, y, z, entity.getBoundingBox().inflate(0.25));
			} catch (Throwable t) {
				occluded = false;
			}
			cache.lodestar$setVis(System.nanoTime(), e, occluded);
		}
	}
}
