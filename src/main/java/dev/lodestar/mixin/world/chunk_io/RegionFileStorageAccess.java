package dev.lodestar.mixin.world.chunk_io;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RegionFileStorage.class)
public interface RegionFileStorageAccess {
	@Invoker("getOrCreateRegionFile")
	RegionFile lodestar$regionFile(ChunkPos pos);
}
