package dev.zenith.mixin.world.region_format;

import dev.zenith.Zenith;
import dev.zenith.util.ChunkEncoder;
import dev.zenith.util.ZenithRegionCodec;
import dev.zenith.util.ZenithRegionFile;
import dev.zenith.util.ZenithRegionStorage;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ForkJoinTask;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.util.ExceptionCollector;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Chunks, entities and POI are stored in the Zenith region format (ZenithRegionFile, ".zr" next to the ".mca"
 * files): zstd with a trained dictionary instead of deflate, and records packed without vanilla's 4 KB sector
 * alignment, about 45% smaller on disk, with 5x faster decompression when loading.
 * <ul>
 * <li>Reads prefer the .zr file and fall back to the vanilla .mca, so existing worlds open as they are.</li>
 * <li>Writes always go to .zr. When a region's .zr file is closed (evicted or the world closes), every chunk
 * still only in the .mca is copied over and the .mca (with its oversized-chunk .mcc files) is deleted.</li>
 * <li>Setting world.region_format=false converts everything back to .mca on the next start (region_export),
 * so Zenith can be removed afterwards. Removing Zenith without that step leaves the .zr chunks unreadable.</li>
 * </ul>
 */
@Mixin(RegionFileStorage.class)
public abstract class RegionFileStorageMixin implements ZenithRegionStorage {
	@Shadow @Final private Long2ObjectLinkedOpenHashMap<Optional<RegionFile>> regionCache;
	@Shadow @Final private Path folder;
	@Shadow @Final private boolean sync;
	@Unique private final Long2ObjectLinkedOpenHashMap<Optional<ZenithRegionFile>> zenith$zrCache = new Long2ObjectLinkedOpenHashMap<>();

	@Shadow
	private @Nullable RegionFile getRegionFile(ChunkPos pos, boolean create) throws IOException {
		throw new AssertionError();
	}

	@Unique
	private Path zenith$zrPath(int regionX, int regionZ) {
		return this.folder.resolve("r." + regionX + "." + regionZ + ZenithRegionFile.EXTENSION);
	}

	@Unique
	private @Nullable ZenithRegionFile zenith$zr(ChunkPos pos, boolean create) throws IOException {
		int rx = pos.getRegionX(), rz = pos.getRegionZ();
		long key = ChunkPos.pack(rx, rz);
		Optional<ZenithRegionFile> cached = this.zenith$zrCache.getAndMoveToFirst(key);
		if (cached != null && (cached.isPresent() || !create)) return cached.orElse(null);
		Path path = this.zenith$zrPath(rx, rz);
		if (!create && !Files.isRegularFile(path)) {
			this.zenith$cache(key, Optional.empty());
			return null;
		}
		FileUtil.createDirectoriesSafe(this.folder);
		ZenithRegionFile file = new ZenithRegionFile(path, this.sync);
		this.zenith$cache(key, Optional.of(file));
		return file;
	}

	@Unique
	private void zenith$cache(long key, Optional<ZenithRegionFile> entry) throws IOException {
		this.zenith$zrCache.putAndMoveToFirst(key, entry);
		if (this.zenith$zrCache.size() > 256) {
			long evictedKey = this.zenith$zrCache.lastLongKey();
			Optional<ZenithRegionFile> evicted = this.zenith$zrCache.removeLast();
			if (evicted.isPresent()) this.zenith$closeAndMigrate(ChunkPos.getX(evictedKey), ChunkPos.getZ(evictedKey), evicted.get());
		}
	}

	/** Copy whatever is still only in the region's .mca into the .zr file, delete the .mca, close the .zr file. */
	@Unique
	private void zenith$closeAndMigrate(int rx, int rz, ZenithRegionFile zr) throws IOException {
		try {
			Path legacyPath = this.folder.resolve("r." + rx + "." + rz + ".mca");
			if (Files.isRegularFile(legacyPath)) {
				ChunkPos any = new ChunkPos(rx << 5, rz << 5);
				RegionFile legacy = this.getRegionFile(any, false);
				if (legacy != null) {
					@SuppressWarnings("unchecked")
					ForkJoinTask<byte[]>[] records = new ForkJoinTask[1024];
					for (int i = 0; i < 1024; i++) {
						if (zr.has(i)) continue;
						ChunkPos pos = new ChunkPos((rx << 5) + (i & 31), (rz << 5) + (i >> 5));
						byte[] nbt;
						try (DataInputStream in = legacy.getChunkDataInputStream(pos)) {
							if (in == null) continue;
							nbt = in.readAllBytes();
						}
						records[i] = ChunkEncoder.POOL.submit(() -> ZenithRegionCodec.encodeRaw(nbt, nbt.length));
					}
					for (int i = 0; i < 1024; i++) {
						if (records[i] != null) zr.append(i, records[i].join());
					}
					zr.commit();
					this.regionCache.remove(ChunkPos.pack(rx, rz));
					legacy.close();
				}
				Files.deleteIfExists(legacyPath);
				for (int i = 0; i < 1024; i++) {
					Files.deleteIfExists(this.folder.resolve("c." + ((rx << 5) + (i & 31)) + "." + ((rz << 5) + (i >> 5)) + ".mcc"));
				}
			}
		} catch (Throwable t) {
			Zenith.LOGGER.error("Could not move region {} {} in {} to the Zenith format; its .mca is kept", rx, rz, this.folder, t);
		} finally {
			zr.close();
		}
	}

	@Override
	public void zenith$writeRecord(ChunkPos pos, byte[] record) throws IOException {
		this.zenith$zr(pos, true).write(ZenithRegionFile.index(pos.x(), pos.z()), record);
	}

	@Unique
	private @Nullable DataInputStream zenith$open(ChunkPos pos) throws IOException {
		ZenithRegionFile zr = this.zenith$zr(pos, false);
		if (zr != null) {
			byte[] record = zr.read(ZenithRegionFile.index(pos.x(), pos.z()));
			if (record != null) return ZenithRegionCodec.decode(record);
		}
		RegionFile legacy = this.getRegionFile(pos, false);
		if (legacy == null) return null;
		DataInputStream in = legacy.getChunkDataInputStream(pos);
		if (in != null && zr == null) this.zenith$zr(pos, true); // region gets migrated when its .zr file closes
		return in;
	}

	/**
	 * @author Zenith
	 * @reason Zenith region format first, vanilla .mca as fallback
	 */
	@Overwrite
	public @Nullable CompoundTag read(final ChunkPos pos) throws IOException {
		try (DataInputStream in = this.zenith$open(pos)) {
			return in == null ? null : NbtIo.read(in);
		}
	}

	/**
	 * @author Zenith
	 * @reason Zenith region format first, vanilla .mca as fallback
	 */
	@Overwrite
	public void scanChunk(final ChunkPos pos, final StreamTagVisitor scanner) throws IOException {
		try (DataInputStream in = this.zenith$open(pos)) {
			if (in != null) NbtIo.parse(in, scanner, NbtAccounter.unlimitedHeap());
		}
	}

	/**
	 * @author Zenith
	 * @reason writes go to the Zenith region format; deleting also deletes the legacy copy
	 */
	@Overwrite
	public void write(final ChunkPos pos, final @Nullable CompoundTag value) throws IOException {
		if (value == null) {
			ZenithRegionFile zr = this.zenith$zr(pos, false);
			if (zr != null) zr.clear(ZenithRegionFile.index(pos.x(), pos.z()));
			RegionFile legacy = this.getRegionFile(pos, false);
			if (legacy != null) legacy.clear(pos);
		} else {
			this.zenith$writeRecord(pos, ZenithRegionCodec.encode(value));
		}
	}

	/**
	 * @author Zenith
	 * @reason flush both formats
	 */
	@Overwrite
	public void flush() throws IOException {
		for (Optional<ZenithRegionFile> entry : this.zenith$zrCache.values()) {
			if (entry.isPresent()) entry.get().flush();
		}
		for (Optional<RegionFile> entry : this.regionCache.values()) {
			if (entry.isPresent()) entry.get().flush();
		}
	}

	/**
	 * @author Zenith
	 * @reason close (and migrate) the Zenith files, then whatever vanilla files are left
	 */
	@Overwrite
	public void close() throws IOException {
		ExceptionCollector<IOException> exception = new ExceptionCollector<>();
		for (var it = this.zenith$zrCache.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
			var entry = it.next();
			if (entry.getValue().isPresent()) {
				try {
					this.zenith$closeAndMigrate(ChunkPos.getX(entry.getLongKey()), ChunkPos.getZ(entry.getLongKey()), entry.getValue().get());
				} catch (IOException e) {
					exception.add(e);
				}
			}
		}
		this.zenith$zrCache.clear();
		for (Optional<RegionFile> entry : this.regionCache.values()) {
			if (entry.isPresent()) {
				try {
					entry.get().close();
				} catch (IOException e) {
					exception.add(e);
				}
			}
		}
		exception.throwIfPresent();
	}
}
