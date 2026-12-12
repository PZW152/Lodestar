package dev.lodestar.mixin.world.chunk_io;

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
	RegionFileVersion lodestar$version();

	@Accessor("info")
	RegionStorageInfo lodestar$info();

	@Invoker("write")
	void lodestar$write(ChunkPos pos, ByteBuffer data);
}
