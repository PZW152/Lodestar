package dev.lodestar.mixin.world.chunk_io;

import dev.lodestar.util.EncodedStore;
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
	@Unique private CompoundTag lodestar$encodedFor;
	@Unique private CompletableFuture<ByteBuffer> lodestar$encoding;

	@Override
	public CompoundTag lodestar$data() {
		return this.data;
	}

	@Override
	public CompletableFuture<Void> lodestar$result() {
		return this.result;
	}

	@Override
	public CompletableFuture<ByteBuffer> lodestar$encoding() {
		return this.data != null && this.lodestar$encodedFor == this.data ? this.lodestar$encoding : null;
	}

	@Override
	public void lodestar$setEncoding(CompoundTag of, CompletableFuture<ByteBuffer> encoding) {
		this.lodestar$encodedFor = of;
		this.lodestar$encoding = encoding;
	}
}
