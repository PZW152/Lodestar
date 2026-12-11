package dev.zenith.bench;

import dev.zenith.Zenith;
import java.util.Arrays;
import net.minecraft.server.MinecraftServer;

/**
 * Reproducible dedicated-server benchmark, active only with -Dzenith.bench=true.
 * Phase 1: forceload a square of chunks on a fresh world and time generation.
 * Phase 2: spawn a fixed mob mix, warm up, then measure tick time over a fixed window while sprinting.
 */
public final class ServerBenchmark {
	public static final boolean ENABLED = Boolean.getBoolean("zenith.bench");
	private static final int RADIUS_BLOCKS = Integer.getInteger("zenith.bench.radius", 160);
	private static final int WARMUP = Integer.getInteger("zenith.bench.warmup", 400);
	private static final int MEASURE = Integer.getInteger("zenith.bench.ticks", 2400);
	private static final boolean GEN_ONLY = Boolean.getBoolean("zenith.bench.genOnly");

	private enum Phase { START, GENERATING, SPAWN, WARMUP, MEASURE, DONE }

	private static Phase phase = Phase.START;
	private static long genStart;
	private static int lastCount = -1;
	private static int stableTicks;
	private static int counter;
	private static long tickStart;
	private static final long[] samples = new long[MEASURE];

	private ServerBenchmark() {
	}

	private static void run(MinecraftServer server, String cmd) {
		var src = server.createCommandSourceStack();
		if (cmd.contains("summon")) src = src.withSuppressedOutput();
		server.getCommands().performPrefixedCommand(src, cmd);
	}

	public static void onTickStart() {
		tickStart = System.nanoTime();
	}

	public static void onTickEnd(MinecraftServer server) {
		long dt = System.nanoTime() - tickStart;
		switch (phase) {
			case START -> {
				int r = RADIUS_BLOCKS;
				run(server, "gamerule advance_time false");
				run(server, "gamerule advance_weather false");
				run(server, "gamerule spawn_mobs false");
				run(server, "time set 18000");
				genStart = System.nanoTime();
				// forceload is capped at 256 chunks per command: add the square as four quadrants
				run(server, "forceload add " + (-r) + " " + (-r) + " -1 -1");
				run(server, "forceload add 0 " + (-r) + " " + (r - 1) + " -1");
				run(server, "forceload add " + (-r) + " 0 -1 " + (r - 1));
				run(server, "forceload add 0 0 " + (r - 1) + " " + (r - 1));
				phase = Phase.GENERATING;
			}
			case GENERATING -> {
				int loaded = server.overworld().getChunkSource().getLoadedChunksCount();
				if (loaded == lastCount) {
					stableTicks++;
				} else {
					stableTicks = 0;
					lastCount = loaded;
				}
				if (stableTicks >= 60) {
					double secs = (System.nanoTime() - genStart) / 1e9 - 60 / 20.0;
					Zenith.LOGGER.info("[BENCH] chunk generation: {} chunks loaded, ~{} s", loaded, String.format("%.2f", secs));
					phase = Phase.SPAWN;
					if (GEN_ONLY) {
						run(server, "forceload remove all");
						run(server, "gamerule advance_time true");
						run(server, "time set 1000");
						phase = Phase.DONE;
						server.halt(false);
					}
				}
			}
			case SPAWN -> {
				// deterministic placement: a fixed grid, each mob on the surface heightmap
				int r = RADIUS_BLOCKS - 16;
				String[][] mix = { {"villager", "150"}, {"cow", "150"}, {"sheep", "100"}, {"zombie", "100"}, {"skeleton", "50"}, {"chicken", "50"} };
				int total = 0;
				for (String[] m : mix) total += Integer.parseInt(m[1]);
				int side = (int) Math.ceil(Math.sqrt(total));
				double step = (2.0 * r) / side;
				int idx = 0;
				for (String[] m : mix) {
					int n = Integer.parseInt(m[1]);
					for (int i = 0; i < n; i++, idx++) {
						int gx = (int) Math.floor(-r + (idx % side + 0.5) * step);
						int gz = (int) Math.floor(-r + (idx / side + 0.5) * step);
						run(server, "execute positioned " + gx + " 0 " + gz + " positioned over motion_blocking run summon " + m[0]
							+ " ~0.5 ~ ~0.5 {Tags:[\"zbench\"],PersistenceRequired:1b}");
					}
				}
				run(server, "tick sprint " + (WARMUP + MEASURE + 1000));
				counter = 0;
				phase = Phase.WARMUP;
			}
			case WARMUP -> {
				if (++counter >= WARMUP) {
					counter = 0;
					phase = Phase.MEASURE;
				}
			}
			case MEASURE -> {
				samples[counter++] = dt;
				if (counter >= MEASURE) {
					report(server);
					phase = Phase.DONE;
					server.halt(false);
				}
			}
			case DONE -> {
			}
		}
	}

	private static void report(MinecraftServer server) {
		long[] s = samples.clone();
		Arrays.sort(s);
		double sum = 0;
		for (long v : s) sum += v;
		double avg = sum / s.length / 1e6;
		int entities = 0;
		for (var e : server.overworld().getAllEntities()) entities++;
		Zenith.LOGGER.info("[BENCH] entities={} ticks={} avg={} ms p50={} ms p95={} ms p99={} ms max={} ms",
			entities, s.length, String.format("%.3f", avg), fmt(s[s.length / 2]), fmt(s[(int) (s.length * 0.95)]),
			fmt(s[(int) (s.length * 0.99)]), fmt(s[s.length - 1]));
	}

	private static String fmt(long nanos) {
		return String.format("%.3f", nanos / 1e6);
	}
}
