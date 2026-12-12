package dev.lodestar.client.util;

/** Per-entity cached result of the ray-cast occlusion test. */
public interface EntityVisCache {
	long lodestar$visCheckedAt();

	int lodestar$visEpoch();

	boolean lodestar$visOccluded();

	void lodestar$setVis(long checkedAt, int epoch, boolean occluded);

	boolean lodestar$visQueued();

	void lodestar$setVisQueued(boolean queued);
}
