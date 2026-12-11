package dev.zenith.bench;

import dev.zenith.Zenith;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * "io" scenario: generate a large square of chunks, then time the autosave (main thread), a flushing save
 * (until everything is on disk), measure the region files, unload everything and time loading it back from disk.
 */
final class IoBenchmark {
	private static final int RADIUS_CHUNKS = Integer.getInteger("zenith.bench.ioRadius", 40);

	private enum Phase { START, GENERATING, SAVE, DRAIN, UNLOADING, RELOADING, DONE }

	private static Phase phase = Phase.START;
	private static long start;
	private static int lastCount = -1;
	private static int stableTicks;
	private static int baseline;
	private static long maxTickNs;
	private static long autosaveNs;
	private static int drainTicks;

	private IoBenchmark() {
	}

	private static void run(MinecraftServer server, String cmd) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
	}

	/** Forced tickets for the whole square, without waiting (chunks generate in the background, as for players). */
	private static void forceload(MinecraftServer server, String action) {
		int r = RADIUS_CHUNKS;
		for (int cx = -r; cx < r; cx++) {
			for (int cz = -r; cz < r; cz++) {
				server.overworld().getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos(cx, cz), action.equals("add"));
			}
		}
	}

	/** @return how many chunks of the square are fully loaded (ticking-ready LevelChunks) */
	private static int full(MinecraftServer server) {
		int r = RADIUS_CHUNKS, n = 0;
		net.minecraft.server.level.ServerChunkCache cache = server.overworld().getChunkSource();
		for (int cx = -r; cx < r; cx++) {
			for (int cz = -r; cz < r; cz++) {
				if (cache.getChunkNow(cx, cz) != null) n++;
			}
		}
		return n;
	}

	/** @return true once every chunk of the square is fully loaded */
	private static boolean done(MinecraftServer server) {
		return full(server) == 4 * RADIUS_CHUNKS * RADIUS_CHUNKS;
	}

	/** @return true once the loaded-chunk count has not changed for 40 ticks */
	private static boolean settled(MinecraftServer server) {
		int loaded = server.overworld().getChunkSource().getLoadedChunksCount();
		if (loaded == lastCount) {
			stableTicks++;
		} else {
			stableTicks = 0;
			lastCount = loaded;
		}
		return stableTicks >= 40;
	}

	private static double secs() {
		return (System.nanoTime() - start) / 1e9;
	}

	/** Total size of the files under root whose parent folder is named folder (any folder when null). */
	private static long size(Path root, String folder) {
		try (Stream<Path> files = Files.walk(root)) {
			return files.filter(Files::isRegularFile)
				.filter(p -> folder == null || p.getParent() != null && p.getParent().getFileName().toString().equals(folder))
				.mapToLong(p -> {
				try {
					return Files.size(p);
				} catch (IOException e) {
					return 0;
				}
			}).sum();
		} catch (IOException e) {
			return -1;
		}
	}

	static void tick(MinecraftServer server, long tickNs) {
		switch (phase) {
			case START -> {
				run(server, "gamerule advance_time false");
				run(server, "gamerule advance_weather false");
				run(server, "gamerule spawn_mobs false");
				long f0 = System.nanoTime();
				run(server, "forceload add 8192 8192 8447 8447"); // 16x16 chunks that do not exist yet
				Zenith.LOGGER.info("[IO] /forceload add of 256 new chunks froze the server {} ms", (System.nanoTime() - f0) / 1_000_000);
				run(server, "forceload remove all");
				baseline = server.overworld().getChunkSource().getLoadedChunksCount();
				start = System.nanoTime();
				maxTickNs = 0;
				forceload(server, "add");
				phase = Phase.GENERATING;
			}
			case GENERATING -> {
				maxTickNs = Math.max(maxTickNs, tickNs);
				if (done(server)) {
					int n = 4 * RADIUS_CHUNKS * RADIUS_CHUNKS;
					double s = secs();
					Zenith.LOGGER.info("[IO] generation: {} chunks in {} s ({} chunks/s), worst tick {} ms", n, String.format("%.2f", s),
						String.format("%.0f", n / s), String.format("%.1f", maxTickNs / 1e6));
					phase = Phase.SAVE;
				}
			}
			case SAVE -> {
				long t0 = System.nanoTime();
				dev.zenith.util.Autosave.active = true; // exactly what MinecraftServer.autoSave does
				try {
					server.saveEverything(true, false, false);
				} finally {
					dev.zenith.util.Autosave.active = false;
				}
				autosaveNs = System.nanoTime() - t0;
				maxTickNs = 0;
				drainTicks = 0;
				phase = Phase.DRAIN;
			}
			case DRAIN -> {
				maxTickNs = Math.max(maxTickNs, tickNs);
				if (++drainTicks < 200) return;
				long t1 = System.nanoTime();
				server.saveEverything(true, true, false); // save-all flush: wait until everything is written
				long t2 = System.nanoTime();
				Path root = server.getWorldPath(LevelResource.ROOT);
				Zenith.LOGGER.info("[IO] save: autosave blocked the server {} ms, worst tick in the 10 s after {} ms, then flush until on disk {} ms",
					autosaveNs / 1_000_000, String.format("%.1f", maxTickNs / 1e6), (t2 - t1) / 1_000_000);
				Zenith.LOGGER.info("[IO] size: region {} KB, entities {} KB, poi {} KB, whole world {} KB", size(root, "region") / 1024,
					size(root, "entities") / 1024, size(root, "poi") / 1024, size(root, null) / 1024);
				forceload(server, "remove");
				lastCount = -1;
				stableTicks = 0;
				phase = Phase.UNLOADING;
			}
			case UNLOADING -> {
				if (settled(server)) {
					Zenith.LOGGER.info("[IO] unloaded down to {} chunks", lastCount);
					start = System.nanoTime();
					maxTickNs = 0;
					lastCount = -1;
					stableTicks = 0;
					forceload(server, "add");
					phase = Phase.RELOADING;
				}
			}
			case RELOADING -> {
				maxTickNs = Math.max(maxTickNs, tickNs);
				if (done(server)) {
					int n = 4 * RADIUS_CHUNKS * RADIUS_CHUNKS;
					double s = secs();
					Zenith.LOGGER.info("[IO] load from disk: {} chunks in {} s ({} chunks/s), worst tick {} ms", n, String.format("%.2f", s),
						String.format("%.0f", n / s), String.format("%.1f", maxTickNs / 1e6));
					phase = Phase.DONE;
					forceload(server, "remove"); // do not leave thousands of force-loaded chunks in a kept world
					dev.zenith.util.Verify.report();
					server.halt(false);
				}
			}
			case DONE -> {
			}
		}
	}
}
