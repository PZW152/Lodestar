package dev.zenith.util;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;

/** IOWorker.PendingStore with its encoding running ahead (see IOWorkerMixin). */
public interface EncodedStore {
	CompoundTag zenith$data();

	CompletableFuture<Void> zenith$result();

	/** @return the encoding of {@link #zenith$data()} if one was started for exactly that tag, else null */
	CompletableFuture<ByteBuffer> zenith$encoding();

	void zenith$setEncoding(CompoundTag of, CompletableFuture<ByteBuffer> encoding);
}
