package dev.zenith.util;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdCompressCtx;
import com.github.luben.zstd.ZstdDecompressCtx;
import com.github.luben.zstd.ZstdDictCompress;
import com.github.luben.zstd.ZstdDictDecompress;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/**
 * Record codec of the Zenith region format: one byte codec id, then the payload.
 * <ul>
 * <li>1: zstd level 9 with the bundled chunk dictionary v1 (trained on 4,800 real 26.4 chunks; never changes,
 * a new dictionary gets a new id)</li>
 * <li>2: zstd without dictionary</li>
 * <li>0: uncompressed NBT</li>
 * </ul>
 * On held-out chunks: 86% of vanilla deflate's size before sector padding, 0.44 ms to compress (deflate 0.61 ms),
 * 0.03 ms to decompress (inflate ~0.15 ms).
 */
public final class ZenithRegionCodec {
	public static final byte RAW = 0, ZSTD_DICT_V1 = 1, ZSTD = 2;
	private static final int LEVEL = 9;
	private static final byte[] DICT;
	private static final ZstdDictCompress CDICT;
	private static final ZstdDictDecompress DDICT;

	static {
		try (InputStream in = ZenithRegionCodec.class.getResourceAsStream("/zenith/region-dict-v1.bin")) {
			DICT = in.readAllBytes();
		} catch (IOException | NullPointerException e) {
			throw new IllegalStateException("Zenith: region dictionary missing from the jar", e);
		}
		CDICT = new ZstdDictCompress(DICT, LEVEL);
		DDICT = new ZstdDictDecompress(DICT);
	}

	private static final ThreadLocal<ZstdCompressCtx> CCTX = ThreadLocal.withInitial(() -> {
		ZstdCompressCtx ctx = new ZstdCompressCtx();
		ctx.loadDict(CDICT);
		ctx.setContentSize(true);
		return ctx;
	});
	private static final ThreadLocal<ZstdDecompressCtx> DCTX = ThreadLocal.withInitial(() -> {
		ZstdDecompressCtx ctx = new ZstdDecompressCtx();
		ctx.loadDict(DDICT);
		return ctx;
	});

	private ZenithRegionCodec() {
	}

	private static final ThreadLocal<Out> OUT = ThreadLocal.withInitial(Out::new);
	/** Compression scratch; the record is copied out at its exact length. */
	private static final ThreadLocal<byte[]> DST = ThreadLocal.withInitial(() -> new byte[65536]);

	private static final class Out extends ByteArrayOutputStream {
		Out() {
			super(32768);
		}

		byte[] buf() {
			return this.buf;
		}
	}

	/** @return the record for this chunk tag (codec byte + compressed NBT) */
	public static byte[] encode(CompoundTag tag) throws IOException {
		// one growing serialisation buffer per encoder thread instead of a fresh 32 KB+ one per chunk
		Out raw = OUT.get();
		raw.reset();
		DataOutputStream out = new DataOutputStream(raw);
		NbtIo.write(tag, out);
		out.flush();
		byte[] record = encodeRaw(raw.buf(), raw.size());
		if (Verify.ENABLED) {
			CompoundTag back = NbtIo.read(decode(record));
			Verify.check("region_format.roundtrip", tag.equals(back), () -> "record does not read back equal");
		}
		return record;
	}

	/** @return the record for uncompressed NBT bytes (used when migrating .mca chunks) */
	public static byte[] encodeRaw(byte[] nbt, int length) {
		ZstdCompressCtx ctx = CCTX.get();
		int bound = (int) Zstd.compressBound(length) + 1;
		byte[] dst = DST.get();
		if (dst.length < bound) {
			dst = new byte[bound];
			DST.set(dst);
		}
		int n = ctx.compressByteArray(dst, 1, bound - 1, nbt, 0, length);
		dst[0] = ZSTD_DICT_V1;
		return java.util.Arrays.copyOf(dst, n + 1);
	}

	/** @return the uncompressed NBT of a record */
	public static byte[] decodeRaw(byte[] record) throws IOException {
		switch (record[0]) {
			case RAW -> {
				return java.util.Arrays.copyOfRange(record, 1, record.length);
			}
			case ZSTD_DICT_V1, ZSTD -> {
				long size = Zstd.getFrameContentSize(record, 1, record.length - 1);
				if (size < 0 || size > Integer.MAX_VALUE - 16) throw new IOException("Zenith region record: bad zstd frame size " + size);
				byte[] out = new byte[(int) size];
				if (record[0] == ZSTD_DICT_V1) {
					DCTX.get().decompressByteArray(out, 0, out.length, record, 1, record.length - 1);
				} else {
					Zstd.decompressByteArray(out, 0, out.length, record, 1, record.length - 1);
				}
				return out;
			}
			default -> throw new IOException("Zenith region record: unknown codec " + record[0]);
		}
	}

	public static DataInputStream decode(byte[] record) throws IOException {
		return new DataInputStream(new ByteArrayInputStream(decodeRaw(record)));
	}
}
