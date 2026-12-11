package dev.zenith.mixin.world.chunk_io;

import dev.zenith.util.RegionBatch;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionBitmap;
import net.minecraft.world.level.chunk.storage.RegionFile;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * "Synchronous chunk writes" (the default in single player on Windows, and on dedicated servers) open region files
 * with DSYNC: every chunk costs two synchronous disk writes, its data and the 8 KB header, and saving 10,000 chunks
 * takes ~9 s. The file is now opened without DSYNC and the same guarantee is kept explicitly:
 * <ul>
 * <li>outside a batch: data write, force, header write, force (exactly what DSYNC gave per write);</li>
 * <li>inside an IOWorker batch: data writes, then one commit per file = force data, write header, force header,
 * then free the replaced sectors. The header never points at data that is not on disk, replaced sectors are never
 * reused before the header that stops pointing at them is on disk, and IOWorker reports a chunk as saved only after
 * its commit.</li>
 * </ul>
 * Files opened without sync are untouched.
 */
@Mixin(RegionFile.class)
public abstract class RegionFileMixin implements RegionBatch.Member {
	@Shadow @Final private FileChannel file;
	@Shadow @Final private IntBuffer offsets;
	@Shadow @Final private IntBuffer timestamps;
	@Shadow @Final protected RegionBitmap usedSectors;
	@Shadow @Final private static Logger LOGGER;

	@Unique private boolean zenith$sync;
	@Unique private boolean zenith$headerDirty;
	@Unique private boolean zenith$inBatch;
	@Unique private IntArrayList zenith$deferredFrees;
	@Unique private ArrayList<Path> zenith$deferredDeletes;

	@Shadow
	private static int getOffsetIndex(ChunkPos pos) {
		throw new AssertionError();
	}

	@Shadow
	private static int getSectorNumber(int offset) {
		throw new AssertionError();
	}

	@Shadow
	private static int getNumSectors(int offset) {
		throw new AssertionError();
	}

	@Shadow
	private static int sizeToSectors(int size) {
		throw new AssertionError();
	}

	@Shadow
	private static int getTimestamp() {
		throw new AssertionError();
	}

	@Shadow
	private Path getExternalChunkPath(ChunkPos pos) {
		throw new AssertionError();
	}

	@Shadow
	private int packSectorOffset(int sectorNumber, int sectorCount) {
		throw new AssertionError();
	}

	@Shadow
	private ByteBuffer createExternalStub() {
		throw new AssertionError();
	}

	@Shadow
	private RegionFile.CommitOp writeToExternalFile(Path path, ByteBuffer data) throws IOException {
		throw new AssertionError();
	}

	@Shadow
	private void writeHeader() throws IOException {
		throw new AssertionError();
	}

	@Redirect(
		method = "<init>(Lnet/minecraft/world/level/chunk/storage/RegionStorageInfo;Ljava/nio/file/Path;Ljava/nio/file/Path;Lnet/minecraft/world/level/chunk/storage/RegionFileVersion;Z)V",
		at = @At(value = "INVOKE", target = "Ljava/nio/channels/FileChannel;open(Ljava/nio/file/Path;[Ljava/nio/file/OpenOption;)Ljava/nio/channels/FileChannel;")
	)
	private FileChannel zenith$openWithoutDsync(Path path, OpenOption[] options) throws IOException {
		for (OpenOption option : options) {
			if (option == StandardOpenOption.DSYNC) {
				this.zenith$sync = true;
				return FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
			}
		}
		return FileChannel.open(path, options);
	}

	@Unique
	private boolean zenith$deferring() {
		if (!this.zenith$sync) return false;
		ArrayList<RegionBatch.Member> batch = RegionBatch.current();
		if (batch == null) return false;
		if (!this.zenith$inBatch) {
			this.zenith$inBatch = true;
			batch.add(this);
		}
		return true;
	}

	/** Header (and replaced sectors) after the data: what DSYNC guaranteed for every single write. */
	@Unique
	private void zenith$writeHeaderDurably() throws IOException {
		if (this.zenith$sync) this.file.force(false);
		this.writeHeader();
		if (this.zenith$sync) this.file.force(false);
	}

	@Override
	public synchronized void zenith$commit() throws IOException {
		this.zenith$inBatch = false;
		if (!this.zenith$headerDirty) return;
		this.zenith$writeHeaderDurably();
		this.zenith$headerDirty = false;
		ArrayList<Path> deletes = this.zenith$deferredDeletes;
		if (deletes != null) {
			for (Path p : deletes) Files.deleteIfExists(p);
			deletes.clear();
		}
		IntArrayList frees = this.zenith$deferredFrees;
		if (frees != null) {
			for (int i = 0; i < frees.size(); i += 2) this.usedSectors.free(frees.getInt(i), frees.getInt(i + 1));
			frees.clear();
		}
	}

	/**
	 * @author Zenith
	 * @reason batched durable writes for sync region files, see class comment; unchanged otherwise
	 */
	@Overwrite
	protected synchronized void write(final ChunkPos pos, final ByteBuffer data) throws IOException {
		int offsetIndex = getOffsetIndex(pos);
		int offset = this.offsets.get(offsetIndex);
		int sectorNumber = getSectorNumber(offset);
		int currentSectorCount = getNumSectors(offset);
		int dataSize = data.remaining();
		int sectorsNeeded = sizeToSectors(dataSize);
		boolean external = sectorsNeeded >= 256;
		if (external && this.zenith$sync) this.zenith$commit(); // rare: keep vanilla's ordering around the external file
		boolean deferring = !external && this.zenith$deferring();
		int newSectorNumber;
		RegionFile.CommitOp commitOp;
		if (external) {
			Path externalChunkPath = this.getExternalChunkPath(pos);
			LOGGER.warn("Saving oversized chunk {} ({} bytes) to external file {}", pos, dataSize, externalChunkPath);
			sectorsNeeded = 1;
			newSectorNumber = this.usedSectors.allocate(sectorsNeeded);
			commitOp = this.writeToExternalFile(externalChunkPath, data);
			ByteBuffer stub = this.createExternalStub();
			this.file.write(stub, newSectorNumber * 4096L);
		} else {
			newSectorNumber = this.usedSectors.allocate(sectorsNeeded);
			commitOp = deferring ? null : () -> Files.deleteIfExists(this.getExternalChunkPath(pos));
			this.file.write(data, newSectorNumber * 4096L);
		}

		this.offsets.put(offsetIndex, this.packSectorOffset(newSectorNumber, sectorsNeeded));
		this.timestamps.put(offsetIndex, getTimestamp());
		if (deferring) {
			this.zenith$headerDirty = true;
			// vanilla deletes a leftover external file right after its (durable) header write: same, at commit
			if (this.zenith$deferredDeletes == null) this.zenith$deferredDeletes = new ArrayList<>();
			this.zenith$deferredDeletes.add(this.getExternalChunkPath(pos));
			if (sectorNumber != 0) {
				if (this.zenith$deferredFrees == null) this.zenith$deferredFrees = new IntArrayList();
				this.zenith$deferredFrees.add(sectorNumber);
				this.zenith$deferredFrees.add(currentSectorCount);
			}
			return;
		}
		this.zenith$writeHeaderDurably();
		commitOp.run();
		if (sectorNumber != 0) {
			this.usedSectors.free(sectorNumber, currentSectorCount);
		}
	}

	/**
	 * @author Zenith
	 * @reason commit pending batch first; durable header for sync files (DSYNC is no longer on the channel)
	 */
	@Overwrite
	public void clear(final ChunkPos pos) throws IOException {
		synchronized (this) {
			if (this.zenith$sync) this.zenith$commit();
			int offsetIndex = getOffsetIndex(pos);
			int offset = this.offsets.get(offsetIndex);
			if (offset != 0) {
				this.offsets.put(offsetIndex, 0);
				this.timestamps.put(offsetIndex, getTimestamp());
				this.zenith$writeHeaderDurably();
				Files.deleteIfExists(this.getExternalChunkPath(pos));
				this.usedSectors.free(getSectorNumber(offset), getNumSectors(offset));
			}
		}
	}

	@Inject(method = "flush", at = @At("HEAD"))
	private void zenith$commitBeforeFlush(CallbackInfo ci) throws IOException {
		this.zenith$commit();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void zenith$commitBeforeClose(CallbackInfo ci) throws IOException {
		this.zenith$commit();
	}
}
