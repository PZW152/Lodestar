package dev.zenith.util;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * One 32x32-chunk region in the Zenith format ("r.X.Z.zr"):
 * <pre>
 * header  8 bytes magic "ZENREG01", 4 bytes format version (1), 4 bytes reserved,
 *         1024 x { 8 bytes record offset (0 = no chunk), 4 bytes record length, 4 bytes timestamp }
 * records codec byte + payload (ZenithRegionCodec), packed back to back with no sector padding
 * </pre>
 * Records are only ever appended. A save writes the record, makes it durable, then rewrites the header and makes
 * that durable (once per batch of chunks, see RegionBatch): whatever a crash interrupts, every header entry points at
 * a complete record, because old records are never overwritten. Space of replaced records is reclaimed by
 * compaction when the file is closed (written to a temporary file, then atomically moved over the old one).
 */
public final class ZenithRegionFile implements RegionBatch.Member, AutoCloseable {
	public static final String EXTENSION = ".zr";
	private static final long MAGIC = 0x5A454E5245473031L; // "ZENREG01"
	private static final int VERSION = 1;
	public static final int HEADER_BYTES = 16 + 1024 * 16;

	private final Path path;
	private final boolean sync;
	private FileChannel file;
	private final long[] offsets = new long[1024];
	private final int[] lengths = new int[1024];
	private final int[] timestamps = new int[1024];
	/** Replaced records are reclaimed once they take more space than the live ones (and at least this much). */
	private static final long COMPACT_MIN = 1L << 20;
	private long end = HEADER_BYTES;
	private long live;
	private boolean dirty;
	private boolean inBatch;

	public ZenithRegionFile(Path path, boolean sync) throws IOException {
		this.path = path;
		this.sync = sync;
		this.file = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
		long size = this.file.size();
		if (size == 0) {
			this.dirty = true;
			this.commit();
			return;
		}
		if (size < HEADER_BYTES) throw new IOException("Zenith region file truncated: " + path);
		ByteBuffer header = ByteBuffer.allocate(HEADER_BYTES);
		readFully(this.file, header, 0);
		header.flip();
		if (header.getLong() != MAGIC) throw new IOException("Not a Zenith region file: " + path);
		int version = header.getInt();
		if (version != VERSION) throw new IOException("Unsupported Zenith region format " + version + ": " + path);
		header.getInt();
		for (int i = 0; i < 1024; i++) {
			long offset = header.getLong();
			int length = header.getInt();
			int timestamp = header.getInt();
			if (offset != 0 && (offset < HEADER_BYTES || length <= 0 || offset + length > size)) {
				continue; // never reachable through the write order; treat as no chunk rather than refuse the region
			}
			this.offsets[i] = offset;
			this.lengths[i] = length;
			this.timestamps[i] = timestamp;
			if (offset != 0) {
				this.end = Math.max(this.end, offset + length);
				this.live += length;
			}
		}
	}

	private static void readFully(FileChannel channel, ByteBuffer buffer, long position) throws IOException {
		while (buffer.hasRemaining()) {
			int n = channel.read(buffer, position + buffer.position());
			if (n < 0) throw new IOException("Unexpected end of region file");
		}
	}

	private static void writeFully(FileChannel channel, ByteBuffer buffer, long position) throws IOException {
		long p = position;
		while (buffer.hasRemaining()) p += channel.write(buffer, p);
	}

	public static int index(int chunkX, int chunkZ) {
		return (chunkX & 31) + (chunkZ & 31) * 32;
	}

	public synchronized boolean has(int index) {
		return this.offsets[index] != 0;
	}

	public synchronized byte[] read(int index) throws IOException {
		long offset = this.offsets[index];
		if (offset == 0) return null;
		ByteBuffer buffer = ByteBuffer.allocate(this.lengths[index]);
		readFully(this.file, buffer, offset);
		return buffer.array();
	}

	public synchronized void write(int index, byte[] record) throws IOException {
		this.append(index, record);
		this.commitOrDefer();
	}

	/** Append without committing; the caller commits (one durable header write for many chunks). */
	public synchronized void append(int index, byte[] record) throws IOException {
		long position = this.end;
		writeFully(this.file, ByteBuffer.wrap(record), position);
		this.end = position + record.length;
		if (this.offsets[index] != 0) this.live -= this.lengths[index];
		this.offsets[index] = position;
		this.lengths[index] = record.length;
		this.timestamps[index] = (int) (System.currentTimeMillis() / 1000L);
		this.live += record.length;
		this.dirty = true;
	}

	public synchronized void clear(int index) throws IOException {
		if (this.offsets[index] == 0) return;
		this.live -= this.lengths[index];
		this.offsets[index] = 0;
		this.lengths[index] = 0;
		this.timestamps[index] = (int) (System.currentTimeMillis() / 1000L);
		this.dirty = true;
		this.commit();
	}

	private void commitOrDefer() throws IOException {
		java.util.ArrayList<RegionBatch.Member> batch = RegionBatch.current();
		if (batch != null) {
			if (!this.inBatch) {
				this.inBatch = true;
				batch.add(this);
			}
			return;
		}
		this.commit();
	}

	/** Reused for every header write (always from a synchronized method, written out before it is filled again). */
	private ByteBuffer headerBuffer;

	private ByteBuffer header() {
		ByteBuffer header = this.headerBuffer;
		if (header == null) this.headerBuffer = header = ByteBuffer.allocate(HEADER_BYTES);
		header.clear();
		header.putLong(MAGIC).putInt(VERSION).putInt(0);
		for (int i = 0; i < 1024; i++) header.putLong(this.offsets[i]).putInt(this.lengths[i]).putInt(this.timestamps[i]);
		return header.flip();
	}

	@Override
	public synchronized void zenith$commit() throws IOException {
		this.commit();
	}

	public synchronized void commit() throws IOException {
		this.inBatch = false;
		if (!this.dirty) return;
		if (this.sync) this.file.force(false);
		writeFully(this.file, this.header(), 0);
		if (this.sync) this.file.force(false);
		this.dirty = false;
		if (this.garbage() > COMPACT_MIN && this.garbage() > this.live) {
			try {
				this.compact();
			} catch (IOException e) {
				dev.zenith.Zenith.LOGGER.warn("Could not compact {}", this.path, e);
			} finally {
				if (!this.file.isOpen()) this.file = FileChannel.open(this.path, StandardOpenOption.READ, StandardOpenOption.WRITE);
			}
		}
	}

	private long garbage() {
		return this.end - HEADER_BYTES - this.live;
	}

	public synchronized void flush() throws IOException {
		this.commit();
		this.file.force(true);
	}

	public synchronized int chunkCount() {
		int n = 0;
		for (long o : this.offsets) if (o != 0) n++;
		return n;
	}

	@Override
	public synchronized void close() throws IOException {
		try {
			this.commit();
			if (this.garbage() > 64 * 1024 && this.garbage() > this.live / 8) this.compact();
		} finally {
			this.file.close();
		}
	}

	/**
	 * Rewrite live records back to back into a new file and atomically replace this one. The channel is closed
	 * afterwards (the caller reopens it if the region stays in use); on failure the old file stays as it was.
	 */
	private void compact() throws IOException {
		Path tmp = this.path.resolveSibling(this.path.getFileName() + ".tmp");
		long[] newOffsets = new long[1024];
		long position = HEADER_BYTES;
		try (FileChannel out = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
			for (int i = 0; i < 1024; i++) {
				if (this.offsets[i] == 0) continue;
				ByteBuffer record = ByteBuffer.allocate(this.lengths[i]);
				readFully(this.file, record, this.offsets[i]);
				record.flip();
				writeFully(out, record, position);
				newOffsets[i] = position;
				position += this.lengths[i];
			}
			long[] old = this.offsets.clone();
			System.arraycopy(newOffsets, 0, this.offsets, 0, 1024);
			ByteBuffer header = this.header();
			System.arraycopy(old, 0, this.offsets, 0, 1024);
			writeFully(out, header, 0);
			out.force(true);
		} catch (IOException e) {
			Files.deleteIfExists(tmp);
			throw e;
		}
		this.file.close();
		try {
			Files.move(tmp, this.path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Files.deleteIfExists(tmp);
			throw e; // old file untouched, offsets unchanged
		}
		System.arraycopy(newOffsets, 0, this.offsets, 0, 1024);
		this.end = position;
	}
}
