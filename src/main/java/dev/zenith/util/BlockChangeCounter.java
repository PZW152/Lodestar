package dev.zenith.util;

/** Implemented by Level via mixin: bumped by every block change in its loaded chunks. */
public interface BlockChangeCounter {
	long zenith$blockChanges();

	void zenith$bumpBlockChanges();
}
