package dev.zenith.client.util;

/** Per-entity cached result of the ray-cast occlusion test. */
public interface EntityVisCache {
	long zenith$visCheckedAt();

	int zenith$visEpoch();

	boolean zenith$visOccluded();

	void zenith$setVis(long checkedAt, int epoch, boolean occluded);

	boolean zenith$visQueued();

	void zenith$setVisQueued(boolean queued);
}
