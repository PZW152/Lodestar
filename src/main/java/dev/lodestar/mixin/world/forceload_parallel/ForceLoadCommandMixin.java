package dev.lodestar.mixin.world.forceload_parallel;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.ForceLoadCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * /forceload add loaded (and generated) its up to 256 chunks one after another, each synchronously before the next
 * ticket was even placed: the server froze for seconds with the worldgen threads mostly idle. All tickets are now
 * placed first and then the chunks are waited for, so they generate in parallel. Same result when the command
 * returns: every newly forced chunk is loaded.
 */
@Mixin(ForceLoadCommand.class)
public abstract class ForceLoadCommandMixin {
	@Unique private static final ThreadLocal<LongArrayList> LODESTAR$PENDING = new ThreadLocal<>();

	@Redirect(method = "changeForceLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setChunkForced(IIZ)Z"))
	private static boolean lodestar$ticketOnly(ServerLevel level, int x, int z, boolean forced) {
		boolean updated = level.getChunkSource().updateChunkForced(new ChunkPos(x, z), forced);
		if (forced && updated) {
			LongArrayList pending = LODESTAR$PENDING.get();
			if (pending == null) LODESTAR$PENDING.set(pending = new LongArrayList());
			pending.add(ChunkPos.pack(x, z));
		}
		return updated;
	}

	@Inject(method = "changeForceLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/commands/CommandResponseTracker;sendFeedback"))
	private static void lodestar$loadAll(CommandSourceStack source, net.minecraft.server.level.ColumnPos from, net.minecraft.server.level.ColumnPos to, boolean add, CallbackInfoReturnable<Integer> cir) {
		LongArrayList pending = LODESTAR$PENDING.get();
		if (pending == null || pending.isEmpty()) return;
		LODESTAR$PENDING.remove();
		ServerLevel level = source.getLevel();
		for (int i = 0; i < pending.size(); i++) {
			long pos = pending.getLong(i);
			level.getChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos));
		}
	}
}
