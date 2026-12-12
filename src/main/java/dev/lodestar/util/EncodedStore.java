package dev.lodestar.util;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;

/** IOWorker.PendingStore with its encoding running ahead (see IOWorkerMixin). */
public interface EncodedStore {
	CompoundTag lodestar$data();

	CompletableFuture<Void> lodestar$result();

	/** @return the encoding of {@link #lodestar$data()} if one was started for exactly that tag, else null */
	CompletableFuture<ByteBuffer> lodestar$encoding();

	void lodestar$setEncoding(CompoundTag of, CompletableFuture<ByteBuffer> encoding);
}
