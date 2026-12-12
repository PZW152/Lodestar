package dev.lodestar.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * Per-thread reusable zlib state for region file chunks. Vanilla creates (and natively allocates, ~260 KB for a
 * deflater) a new Deflater or Inflater for every chunk it saves or loads. Same level, same strategy, same 512-byte
 * buffers, so the compressed bytes are identical. A stream that is still open when another one is requested on the
 * same thread simply gets a fresh one.
 */
public final class ZipPool {
	private static final ThreadLocal<PooledDeflaterStream.Slot> DEFLATERS = ThreadLocal.withInitial(PooledDeflaterStream.Slot::new);
	private static final ThreadLocal<PooledInflaterStream.Slot> INFLATERS = ThreadLocal.withInitial(PooledInflaterStream.Slot::new);

	private ZipPool() {
	}

	public static OutputStream deflate(OutputStream out) {
		PooledDeflaterStream.Slot slot = DEFLATERS.get();
		if (slot.inUse) return new DeflaterOutputStream(out);
		slot.inUse = true;
		slot.deflater.reset();
		return new PooledDeflaterStream(out, slot);
	}

	public static InputStream inflate(InputStream in) {
		PooledInflaterStream.Slot slot = INFLATERS.get();
		if (slot.inUse) return new InflaterInputStream(in);
		slot.inUse = true;
		slot.inflater.reset();
		return new PooledInflaterStream(in, slot);
	}

	private static final class PooledDeflaterStream extends DeflaterOutputStream {
		private static final class Slot {
			final Deflater deflater = new Deflater();
			boolean inUse;
		}

		private Slot slot;

		PooledDeflaterStream(OutputStream out, Slot slot) {
			super(out, slot.deflater);
			this.slot = slot;
		}

		@Override
		public void close() throws IOException {
			try {
				super.close();
			} finally {
				Slot s = this.slot;
				this.slot = null;
				if (s != null) s.inUse = false;
			}
		}
	}

	private static final class PooledInflaterStream extends InflaterInputStream {
		private static final class Slot {
			final Inflater inflater = new Inflater();
			boolean inUse;
		}

		private Slot slot;

		PooledInflaterStream(InputStream in, Slot slot) {
			super(in, slot.inflater);
			this.slot = slot;
		}

		@Override
		public void close() throws IOException {
			try {
				super.close();
			} finally {
				Slot s = this.slot;
				this.slot = null;
				if (s != null) s.inUse = false;
			}
		}
	}
}
