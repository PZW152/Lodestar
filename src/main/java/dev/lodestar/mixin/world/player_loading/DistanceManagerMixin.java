package dev.lodestar.mixin.world.player_loading;

import net.minecraft.server.level.DistanceManager;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Chunks around a player are requested through a throttle that lets at most 4 chunks be in flight at once, and a
 * chunk only leaves the throttle when it has become entity-ticking (it and its neighbours loaded and promoted). With
 * several main-thread hops per chunk that caps loading around a player at about 17 chunks per tick no matter how many
 * cores the machine has: opening a world or flying into terrain kept 2-3 of 19 worker threads busy. The cap now
 * scales with the worker pool (4 per worker thread, at least vanilla's 4). Order is unchanged (nearest first, same
 * priority queue); only more of the queue runs at the same time.
 */
@Mixin(DistanceManager.class)
public abstract class DistanceManagerMixin {
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ThrottlingChunkTaskDispatcher;<init>(Lnet/minecraft/util/thread/TaskScheduler;Ljava/util/concurrent/Executor;I)V"), index = 2)
	private int lodestar$inFlight(int vanilla) {
		return Math.max(vanilla, Util.maxAllowedExecutorThreads() * 4);
	}
}
