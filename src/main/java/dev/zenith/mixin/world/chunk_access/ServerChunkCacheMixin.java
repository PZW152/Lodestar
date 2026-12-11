package dev.zenith.mixin.world.chunk_access;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Level.getBlockState / getChunk on the server thread end up here. Vanilla only has a 4-entry cache; on a miss it
 * builds a chunk future, adds a short-lived ticket and pumps the task queue until the (already completed) future
 * is done. With hundreds of entities spread over many chunks that 4-entry cache misses constantly.
 * For FULL requests we first try getChunkNow (cache + visible holder lookup, no tickets, no futures), as Paper does;
 * a chunk that is already FULL is returned unchanged, anything else falls through to vanilla.
 */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
	@Shadow @Final private Thread mainThread;

	@Shadow
	public abstract @Nullable LevelChunk getChunkNow(int x, int z);

	@Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("HEAD"), cancellable = true)
	private void zenith$fastFullChunk(int x, int z, ChunkStatus targetStatus, boolean loadOrGenerate, CallbackInfoReturnable<ChunkAccess> cir) {
		if (targetStatus == ChunkStatus.FULL && Thread.currentThread() == this.mainThread) {
			LevelChunk chunk = this.getChunkNow(x, z);
			if (chunk != null) cir.setReturnValue(chunk);
		}
	}
}
