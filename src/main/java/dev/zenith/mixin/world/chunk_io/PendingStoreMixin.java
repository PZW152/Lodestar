package dev.zenith.mixin.world.chunk_io;

import dev.zenith.util.EncodedStore;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.world.level.chunk.storage.IOWorker$PendingStore")
public abstract class PendingStoreMixin implements EncodedStore {
	@Shadow private CompoundTag data;
	@Shadow @Final private CompletableFuture<Void> result;
	@Unique private CompoundTag zenith$encodedFor;
	@Unique private CompletableFuture<ByteBuffer> zenith$encoding;

	@Override
	public CompoundTag zenith$data() {
		return this.data;
	}

	@Override
	public CompletableFuture<Void> zenith$result() {
		return this.result;
	}

	@Override
	public CompletableFuture<ByteBuffer> zenith$encoding() {
		return this.data != null && this.zenith$encodedFor == this.data ? this.zenith$encoding : null;
	}

	@Override
	public void zenith$setEncoding(CompoundTag of, CompletableFuture<ByteBuffer> encoding) {
		this.zenith$encodedFor = of;
		this.zenith$encoding = encoding;
	}
}
