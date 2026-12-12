package dev.lodestar.util;

import java.io.IOException;
import java.util.ArrayList;

/**
 * Batching of synchronous region-file writes. Inside a batch (an IOWorker task on its own thread), region files
 * opened in sync mode defer their header write and freed sectors; {@link Member#lodestar$commit()} then makes the
 * chunk data durable, writes the header, makes it durable and only then releases the old sectors.
 */
public final class RegionBatch {
	private static final ThreadLocal<ArrayList<Member>> CURRENT = new ThreadLocal<>();

	private RegionBatch() {
	}

	public interface Member {
		void lodestar$commit() throws IOException;
	}

	public static ArrayList<Member> begin() {
		ArrayList<Member> list = new ArrayList<>();
		CURRENT.set(list);
		return list;
	}

	public static void end() {
		CURRENT.remove();
	}

	/** @return the open batch of this thread, or null */
	public static ArrayList<Member> current() {
		return CURRENT.get();
	}
}
