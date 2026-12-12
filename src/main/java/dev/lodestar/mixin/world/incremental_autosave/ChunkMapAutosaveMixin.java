package dev.lodestar.mixin.world.incremental_autosave;

import dev.lodestar.util.Autosave;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The 5-minute autosave serializes every changed chunk on the server thread in one tick (11k freshly generated
 * chunks: ~0.6-0.8 s frozen; with many players or a fast flight, a visible hitch every 5 minutes). Instead, the
 * autosave queues them into vanilla's own eager-save queue, which saves them over the next ticks while the tick
 * has time left. Whatever is still unsaved 60 s later is saved at once the vanilla way. Level data, players and
 * entities are still saved by the autosave itself; save-all, quitting and shutdown are unchanged (they flush).
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapAutosaveMixin {
	@Shadow @Final private LongSet chunksToEagerlySave;
	@Shadow @Final private Long2LongMap nextChunkSaveTime;
	@Shadow private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;
	@Unique private long lodestar$backlogDeadline;

	@Shadow
	protected abstract void saveAllChunks(boolean flushStorage);

	@Inject(method = "saveAllChunks", at = @At("HEAD"), cancellable = true)
	private void lodestar$incrementalAutosave(boolean flushStorage, CallbackInfo ci) {
		if (flushStorage) {
			this.lodestar$backlogDeadline = 0;
			return;
		}
		if (!Autosave.active) return;
		ci.cancel();
		this.nextChunkSaveTime.clear(); // as vanilla's autosave does: everything changed is due now
		for (ChunkHolder holder : this.visibleChunkMap.values()) {
			if (!holder.wasAccessibleSinceLastSave()) continue;
			ChunkAccess chunk = holder.getLatestChunk();
			if (chunk != null && chunk.isUnsaved()) this.chunksToEagerlySave.add(holder.getPos().pack());
		}
		if (this.lodestar$backlogDeadline == 0) this.lodestar$backlogDeadline = System.currentTimeMillis() + 60_000L;
	}

	@Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"))
	private void lodestar$backlogDeadline(BooleanSupplier haveTime, CallbackInfo ci) {
		long deadline = this.lodestar$backlogDeadline;
		if (deadline == 0) return;
		if (this.chunksToEagerlySave.isEmpty()) {
			this.lodestar$backlogDeadline = 0;
		} else if (System.currentTimeMillis() > deadline) {
			this.lodestar$backlogDeadline = 0;
			this.saveAllChunks(false); // Autosave.active is false here: vanilla's full pass
		}
	}
}
