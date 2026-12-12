package dev.lodestar.mixin.world.parallel_features;

import dev.lodestar.util.FeatureScheduler;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.util.Util;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Feature decoration of chunks that do not share neighbours runs in parallel. See FeatureScheduler. */
@Mixin(ChunkStatusTasks.class)
public abstract class ChunkStatusTasksMixin {
	@Unique private static final Map<ServerLevel, FeatureScheduler> LODESTAR$SCHEDULERS = new WeakHashMap<>();

	@Shadow
	private static void dropNoiseBiomes(ChunkAccess chunk) {
		throw new AssertionError();
	}

	@Unique
	private static FeatureScheduler lodestar$scheduler(ServerLevel level) {
		synchronized (LODESTAR$SCHEDULERS) {
			return LODESTAR$SCHEDULERS.computeIfAbsent(level, l -> new FeatureScheduler(Util.backgroundExecutor()));
		}
	}

	/**
	 * @author Lodestar
	 * @reason same body, run on the worldgen pool under a 3x3 neighbourhood lock instead of inline on the serial
	 * worldgen executor
	 */
	@Overwrite
	public static CompletableFuture<ChunkAccess> generateFeatures(
		final WorldGenContext context, final ChunkStep step, final StaticCache2D<GenerationChunkHolder> chunks, final ChunkAccess chunk
	) {
		ServerLevel level = context.level();
		return lodestar$scheduler(level).submit(chunk.getPos(), () -> {
			dropNoiseBiomes(chunk);
			WorldGenRegion region = new WorldGenRegion(level, chunks, step, chunk);
			if (!SharedConstants.DEBUG_DISABLE_FEATURES) {
				context.generator().applyBiomeDecoration(region, chunk, level.structureManager().forWorldGenRegion(region));
			}

			Blender.generateBorderTicks(region, chunk);
			return chunk;
		});
	}
}
