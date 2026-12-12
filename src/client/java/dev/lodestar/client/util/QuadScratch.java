package dev.lodestar.client.util;

import org.joml.Vector3f;

/** Per-thread scratch vectors for transforming one quad at a time. */
public final class QuadScratch {
	private static final ThreadLocal<Vector3f[]> SCRATCH = ThreadLocal.withInitial(() -> new Vector3f[] {new Vector3f(), new Vector3f()});

	private QuadScratch() {
	}

	public static Vector3f[] get() {
		return SCRATCH.get();
	}
}
