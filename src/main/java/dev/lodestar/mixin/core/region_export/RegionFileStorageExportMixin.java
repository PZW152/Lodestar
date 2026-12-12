package dev.lodestar.mixin.core.region_export;

import dev.lodestar.Lodestar;
import dev.lodestar.LodestarConfig;
import dev.lodestar.util.LodestarRegionCodec;
import dev.lodestar.util.LodestarRegionFile;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The way back to vanilla: with world.region_format=false (or -Dlodestar.allOff), every Lodestar region file in a
 * storage folder is converted back into vanilla .mca when the world opens, chunk by chunk, before anything reads it.
 * After one start like that the world no longer needs Lodestar.
 */
@Mixin(RegionFileStorage.class)
public abstract class RegionFileStorageExportMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$exportIfDisabled(RegionStorageInfo info, Path folder, boolean sync, CallbackInfo ci) {
		if (LodestarConfig.isEnabled("world.region_format") || !Files.isDirectory(folder)) return;
		List<Path> files;
		try (Stream<Path> list = Files.list(folder)) {
			files = list.filter(p -> p.getFileName().toString().endsWith(LodestarRegionFile.EXTENSION)).toList();
		} catch (IOException e) {
			Lodestar.LOGGER.error("Could not list {}", folder, e);
			return;
		}
		for (Path zrPath : files) {
			String[] parts = zrPath.getFileName().toString().split("\\.");
			try {
				int rx = Integer.parseInt(parts[1]), rz = Integer.parseInt(parts[2]);
				try (LodestarRegionFile zr = new LodestarRegionFile(zrPath, sync);
					RegionFile mca = new RegionFile(info, folder.resolve("r." + rx + "." + rz + ".mca"), folder, sync)) {
					for (int i = 0; i < 1024; i++) {
						byte[] record = zr.read(i);
						if (record == null) continue;
						try (DataOutputStream out = mca.getChunkDataOutputStream(new ChunkPos((rx << 5) + (i & 31), (rz << 5) + (i >> 5)))) {
							out.write(LodestarRegionCodec.decodeRaw(record));
						}
					}
				}
				Files.delete(zrPath);
				Lodestar.LOGGER.info("Converted {} back to the vanilla region format", zrPath);
			} catch (Throwable t) {
				Lodestar.LOGGER.error("Could not convert {} back to the vanilla format; it is kept", zrPath, t);
			}
		}
	}
}
