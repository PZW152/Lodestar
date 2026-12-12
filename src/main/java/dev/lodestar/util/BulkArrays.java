package dev.lodestar.util;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Big-endian bulk conversion for NBT long/int arrays: the same bytes as writeLong/readLong per element, but moved
 * through a reused 8 KB buffer in one write/readFully call per block instead of one stream call per element
 * (chunk sections are mostly long arrays: block states, heightmaps).
 */
public final class BulkArrays {
	private static final int BLOCK = 8192;
	private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> ByteBuffer.allocate(BLOCK));

	private BulkArrays() {
	}

	public static void writeLongs(DataOutput out, long[] data) throws IOException {
		ByteBuffer buf = BUFFER.get();
		byte[] bytes = buf.array();
		for (int i = 0; i < data.length; ) {
			int n = Math.min(BLOCK / 8, data.length - i);
			buf.clear();
			buf.asLongBuffer().put(data, i, n);
			out.write(bytes, 0, n * 8);
			i += n;
		}
	}

	public static void readLongs(DataInput in, long[] data) throws IOException {
		ByteBuffer buf = BUFFER.get();
		byte[] bytes = buf.array();
		for (int i = 0; i < data.length; ) {
			int n = Math.min(BLOCK / 8, data.length - i);
			in.readFully(bytes, 0, n * 8);
			buf.clear();
			buf.asLongBuffer().get(data, i, n);
			i += n;
		}
	}

	public static void writeInts(DataOutput out, int[] data) throws IOException {
		ByteBuffer buf = BUFFER.get();
		byte[] bytes = buf.array();
		for (int i = 0; i < data.length; ) {
			int n = Math.min(BLOCK / 4, data.length - i);
			buf.clear();
			buf.asIntBuffer().put(data, i, n);
			out.write(bytes, 0, n * 4);
			i += n;
		}
	}

	public static void readInts(DataInput in, int[] data) throws IOException {
		ByteBuffer buf = BUFFER.get();
		byte[] bytes = buf.array();
		for (int i = 0; i < data.length; ) {
			int n = Math.min(BLOCK / 4, data.length - i);
			in.readFully(bytes, 0, n * 4);
			buf.clear();
			buf.asIntBuffer().get(data, i, n);
			i += n;
		}
	}
}
