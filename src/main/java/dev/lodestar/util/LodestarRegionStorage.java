package dev.lodestar.util;

import java.io.IOException;
import net.minecraft.world.level.ChunkPos;

/** RegionFileStorage using the Lodestar region format (world.region_format). */
public interface LodestarRegionStorage {
	/** Store an already encoded record (LodestarRegionCodec.encode). */
	void lodestar$writeRecord(ChunkPos pos, byte[] record) throws IOException;
}
