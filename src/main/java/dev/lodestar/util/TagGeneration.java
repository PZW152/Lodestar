package dev.lodestar.util;

/** Bumped whenever any registry rebinds its tags (datapack reload, joining a server); invalidates tag-derived caches. */
public final class TagGeneration {
	private static volatile int generation = 1;

	private TagGeneration() {
	}

	public static int get() {
		return generation;
	}

	public static void bump() {
		int next = generation + 1;
		generation = next == 0 ? 1 : next;
	}
}
