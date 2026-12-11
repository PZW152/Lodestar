package dev.zenith.util;

import java.io.IOException;
import net.minecraft.world.level.ChunkPos;

/** RegionFileStorage using the Zenith region format (world.region_format). */
public interface ZenithRegionStorage {
	/** Store an already encoded record (ZenithRegionCodec.encode). */
	void zenith$writeRecord(ChunkPos pos, byte[] record) throws IOException;
}
