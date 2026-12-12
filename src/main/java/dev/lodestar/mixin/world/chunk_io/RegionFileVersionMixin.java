package dev.lodestar.mixin.world.chunk_io;

import dev.lodestar.util.ZipPool;
import java.io.InputStream;
import java.io.OutputStream;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Reusable zlib state for the "deflate" chunk compression (the default). See ZipPool. */
@Mixin(RegionFileVersion.class)
public abstract class RegionFileVersionMixin {
	@Redirect(method = "lambda$static$3", at = @At(value = "NEW", target = "java/util/zip/DeflaterOutputStream"))
	private static java.util.zip.DeflaterOutputStream lodestar$pooledDeflater(OutputStream out) {
		return (java.util.zip.DeflaterOutputStream) ZipPool.deflate(out);
	}

	@Redirect(method = "lambda$static$2", at = @At(value = "NEW", target = "java/util/zip/InflaterInputStream"))
	private static java.util.zip.InflaterInputStream lodestar$pooledInflater(InputStream in) {
		return (java.util.zip.InflaterInputStream) ZipPool.inflate(in);
	}
}
