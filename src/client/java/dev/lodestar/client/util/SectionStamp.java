package dev.lodestar.client.util;

/** Frame generation in which a render section was last in the frustum-and-occlusion visible list. */
public interface SectionStamp {
	int lodestar$stamp();

	void lodestar$setStamp(int stamp);
}
