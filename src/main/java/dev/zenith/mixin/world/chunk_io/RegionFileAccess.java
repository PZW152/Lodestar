package dev.zenith.mixin.world.chunk_io;

import java.nio.ByteBuffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RegionFile.class)
public interface RegionFileAccess {
	@Accessor("version")
	RegionFileVersion zenith$version();

	@Accessor("info")
	RegionStorageInfo zenith$info();

	@Invoker("write")
	void zenith$write(ChunkPos pos, ByteBuffer data);
}
