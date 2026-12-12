package dev.lodestar.util;

/** Implemented by Level via mixin: bumped by every block change in its loaded chunks. */
public interface BlockChangeCounter {
	long lodestar$blockChanges();

	void lodestar$bumpBlockChanges();
}
