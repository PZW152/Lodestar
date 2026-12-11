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
	/** "behaviour": daytime, villagers + job sites in the west half, husks + turtle eggs in the east half. */
	private static final String SCENARIO = System.getProperty("zenith.bench.scenario", "perf");

	private enum Phase { START, GENERATING, SPAWN, WARMUP, MEASURE, DONE }

	private static Phase phase = Phase.START;
	private static long genStart;
	private static int lastCount = -1;
	private static int stableTicks;
	private static int counter;
	private static long tickStart;
	private static final long[] samples = new long[MEASURE];
	private static final java.util.List<net.minecraft.core.BlockPos> EGGS = new java.util.ArrayList<>();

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
		if (SCENARIO.equals("io")) {
			IoBenchmark.tick(server, dt);
			return;
		}
		switch (phase) {
			case START -> {
				int r = RADIUS_BLOCKS;
				run(server, "gamerule advance_time false");
				run(server, "gamerule advance_weather false");
				run(server, "gamerule spawn_mobs false");
				run(server, "time set 18000");
				genStart = System.nanoTime();
				// forceload is capped at 256 chunks per command: add the square in 16x16-chunk tiles
				for (int x = -r; x < r; x += 256) {
					for (int z = -r; z < r; z += 256) {
						run(server, "forceload add " + x + " " + z + " " + Math.min(x + 255, r - 1) + " " + Math.min(z + 255, r - 1));
					}
				}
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
				if (SCENARIO.equals("tnt")) {
					TntBenchmark.tick(server, dt);
					return;
				}
				if (SCENARIO.equals("bugs")) {
					for (int i = 0; i < 10; i++) {
						int x = -60 + i * 12;
						run(server, "execute positioned " + x + " 0 40 positioned over motion_blocking run summon chicken ~ ~ ~ {PersistenceRequired:1b}");
						run(server, "execute positioned " + x + " 0 40 positioned over motion_blocking run summon lightning_bolt ~ ~ ~");
					}
					run(server, "tick sprint " + (WARMUP + MEASURE + 1000));
					counter = 0;
					phase = Phase.WARMUP;
					return;
				}
				if (SCENARIO.equals("behaviour")) {
					spawnBehaviourScenario(server);
					run(server, "tick sprint " + (WARMUP + MEASURE + 1000));
					counter = 0;
					phase = Phase.WARMUP;
					return;
				}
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
				// behaviour probes: villager job sites (POI search) and turtle eggs (zombie RemoveBlockGoal)
				var level = server.overworld();
				for (int i = 0; i < 90; i++) {
					int gx = (int) Math.floor(-r + ((i * 7) % side + 0.5) * step) + 2;
					int gz = (int) Math.floor(-r + (((i * 7) / side) % side + 0.5) * step) + 1;
					int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, gx, gz);
					var pos = new net.minecraft.core.BlockPos(gx, gy, gz);
					if (i < 60) {
						level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.COMPOSTER.defaultBlockState());
					} else {
						level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.TURTLE_EGG.defaultBlockState());
						EGGS.add(pos.immutable());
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

	private static void spawnBehaviourScenario(MinecraftServer server) {
		var level = server.overworld();
		run(server, "time set 6000");
		int r = RADIUS_BLOCKS - 24;
		java.util.function.BiFunction<Integer, Integer, net.minecraft.core.BlockPos> surface = (x, z) ->
			new net.minecraft.core.BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z);
		// west half: 100 villagers, 70 composters
		for (int i = 0; i < 100; i++) {
			int x = -r + (i % 10) * (r / 10), z = -r + (i / 10) * (2 * r / 10);
			run(server, "summon villager " + x + " " + surface.apply(x, z).getY() + " " + z + " {PersistenceRequired:1b}");
		}
		for (int i = 0; i < 70; i++) {
			int x = -r + 3 + (i % 10) * (r / 10), z = -r + 2 + (i / 10) * (2 * r / 7);
			level.setBlockAndUpdate(surface.apply(x, z), net.minecraft.world.level.block.Blocks.COMPOSTER.defaultBlockState());
		}
		// east half: 60 husks, 40 turtle eggs
		for (int i = 0; i < 60; i++) {
			int x = 24 + (i % 6) * (r / 6), z = -r + (i / 6) * (2 * r / 10);
			run(server, "summon husk " + x + " " + surface.apply(x, z).getY() + " " + z + " {PersistenceRequired:1b}");
		}
		for (int i = 0; i < 40; i++) {
			int x = 26 + (i % 8) * (r / 8), z = -r + 3 + (i / 8) * (2 * r / 5);
			var pos = surface.apply(x, z);
			level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.TURTLE_EGG.defaultBlockState());
			EGGS.add(pos.immutable());
		}
	}

	private static void bugReport(MinecraftServer server) {
		var level = server.overworld();
		int items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
			new net.minecraft.world.phys.AABB(-70, level.getMinY(), 30, 60, level.getMaxY(), 50)).size();
		var wolf = net.minecraft.world.entity.EntityTypes.WOLF.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		var rcon = new net.minecraft.server.rcon.RconConsoleSource(server);
		rcon.prepareForCommand();
		rcon.sendSystemMessage(net.minecraft.network.chat.Component.literal("line1"));
		rcon.sendSystemMessage(net.minecraft.network.chat.Component.literal("line2"));
		var player = net.minecraft.server.level.ServerPlayer.class;
		var chicken = net.minecraft.world.entity.EntityTypes.CHICKEN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		var zv = net.minecraft.world.entity.EntityTypes.ZOMBIE_VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		String jockey = "n/a";
		if (chicken != null && zv != null) {
			chicken.setPos(0.5, 200, 0.5);
			zv.setPos(0.5, 200, 0.5);
			zv.setBaby(true);
			level.addFreshEntity(chicken);
			level.addFreshEntity(zv);
			zv.startRiding(chicken, true, false);
			var villager = zv.convertTo(net.minecraft.world.entity.EntityTypes.VILLAGER, net.minecraft.world.entity.ConversionParams.single(zv, false, false), v -> {});
			jockey = villager == null ? "null" : String.valueOf(villager.getVehicle() != null);
		}
		Zenith.LOGGER.info("[BUGS] cured baby villager still riding chicken={}", jockey);
		Zenith.LOGGER.info("[BUGS] lightning: chicken drops surviving={} | wild wolf canFallInLove={} | rcon={}",
			items, wolf != null && wolf.canFallInLove(), rcon.getCommandResponse().replace("\n", "\\n"));
	}

	private static void report(MinecraftServer server) {
		if (SCENARIO.equals("bugs")) bugReport(server);
		long[] s = samples.clone();
		Arrays.sort(s);
		double sum = 0;
		for (long v : s) sum += v;
		double avg = sum / s.length / 1e6;
		int entities = 0, villagers = 0, employed = 0, inWall = 0, belowWorld = 0;
		var level = server.overworld();
		for (var e : level.getAllEntities()) {
			entities++;
			if (e instanceof net.minecraft.world.entity.npc.villager.Villager v) {
				villagers++;
				if (v.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE).isPresent()) employed++;
			}
			if (e instanceof net.minecraft.world.entity.LivingEntity le && le.isInWall()) inWall++;
			if (e.getY() < level.getMinY()) belowWorld++;
		}
		int eggsLeft = 0;
		for (var pos : EGGS) if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.TURTLE_EGG)) eggsLeft++;
		dev.zenith.util.Verify.report();
		// MC-2025 probe: save + reload every mob, count bounding boxes that change
		int checked = 0, drifted = 0;
		for (var e : level.getAllEntities()) {
			if (!(e instanceof net.minecraft.world.entity.Mob) || e.isPassenger()) continue;
			var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
			e.saveWithoutId(out);
			var copy = e.getType().create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
			if (copy == null) continue;
			copy.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
			checked++;
			if (!copy.getBoundingBox().equals(e.getBoundingBox())) drifted++;
		}
		Zenith.LOGGER.info("[BENCH] MC-2025 reload probe: mobs={} boundingBoxChangedOnReload={}", checked, drifted);
		Zenith.LOGGER.info("[BENCH] behaviour: villagers={} withJobSite={} turtleEggsLeft={}/{} mobsInWall={} belowWorld={}",
			villagers, employed, eggsLeft, EGGS.size(), inWall, belowWorld);
		Zenith.LOGGER.info("[BENCH] entities={} ticks={} avg={} ms p50={} ms p95={} ms p99={} ms max={} ms",
			entities, s.length, String.format("%.3f", avg), fmt(s[s.length / 2]), fmt(s[(int) (s.length * 0.95)]),
			fmt(s[(int) (s.length * 0.99)]), fmt(s[s.length - 1]));
	}

	private static String fmt(long nanos) {
		return String.format("%.3f", nanos / 1e6);
	}
}
