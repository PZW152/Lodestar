package dev.zenith.util;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;

/**
 * Encodes a chunk's NBT into the exact bytes RegionFile.ChunkBuffer would hand to RegionFile.write (4-byte length,
 * version byte, compressed NBT), so the IO worker's single thread no longer serializes and deflates every chunk
 * itself: a batch is encoded on all cores and then written in order.
 */
public final class ChunkEncoder {
	public static final int PARALLELISM = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
	/** How many pending stores per IO worker are encoded ahead. */
	public static final int LOOKAHEAD = PARALLELISM * 4;
	/** Encodings in flight per IO worker while nobody waits for the writes (vanilla: one, on the IO thread). */
	public static final int BACKGROUND_LOOKAHEAD = 2;
	public static final ForkJoinPool POOL = new ForkJoinPool(PARALLELISM, pool -> {
		ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
		t.setName("Zenith Chunk Encoder-" + t.getPoolIndex());
		t.setDaemon(true);
		t.setPriority(Thread.NORM_PRIORITY - 1);
		return t;
	}, null, false);

	private ChunkEncoder() {
	}

	private static final class Buffer extends ByteArrayOutputStream {
		Buffer(int versionId) {
			super(8096);
			write(0);
			write(0);
			write(0);
			write(0);
			write(versionId);
		}

		ByteBuffer result() {
			ByteBuffer result = ByteBuffer.wrap(this.buf, 0, this.count);
			result.putInt(0, this.count - 5 + 1);
			return result;
		}
	}

	public static ByteBuffer encode(CompoundTag tag, RegionFileVersion version) throws IOException {
		Buffer buffer = new Buffer(version.getId());
		try (DataOutputStream output = new DataOutputStream(version.wrap(buffer))) {
			NbtIo.write(tag, output);
		}
		ByteBuffer result = buffer.result();
		if (Verify.ENABLED) verify(tag, version, result);
		return result;
	}

	/** Under -Pverify: same bytes as a fresh vanilla deflater, and they read back to an equal tag. */
	private static void verify(CompoundTag tag, RegionFileVersion version, ByteBuffer result) throws IOException {
		byte[] ours = java.util.Arrays.copyOfRange(result.array(), 5, result.limit());
		if (version.getId() == 2) {
			ByteArrayOutputStream reference = new ByteArrayOutputStream();
			try (DataOutputStream out = new DataOutputStream(new java.util.zip.DeflaterOutputStream(reference))) {
				NbtIo.write(tag, out);
			}
			Verify.check("chunk_io.encode", java.util.Arrays.equals(ours, reference.toByteArray()), () -> "deflate output differs");
		}
		try (java.io.DataInputStream in = new java.io.DataInputStream(version.wrap(new java.io.ByteArrayInputStream(ours)))) {
			CompoundTag back = NbtIo.read(in);
			Verify.check("chunk_io.roundtrip", tag.equals(back), () -> "chunk NBT does not read back equal");
		}
	}
}
