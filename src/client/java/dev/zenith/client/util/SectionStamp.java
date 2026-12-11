package dev.zenith.client.util;

/** Frame generation in which a render section was last in the frustum-and-occlusion visible list. */
public interface SectionStamp {
	int zenith$stamp();

	void zenith$setStamp(int stamp);
}
