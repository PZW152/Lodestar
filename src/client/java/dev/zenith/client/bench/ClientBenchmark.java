package dev.zenith.client.bench;

import dev.zenith.Zenith;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.client.Minecraft;

/**
 * Scripted client benchmark, active only with -Dzenith.clientBench=true (launch with --quickPlaySingleplayer).
 * Waits for the world to finish building chunk meshes, then renders a fixed number of frames while turning the
 * camera by a fixed angle per frame, and reports frame-time statistics before quitting.
 */
public final class ClientBenchmark {
	public static final boolean ENABLED = Boolean.getBoolean("zenith.clientBench");
	private static final int FRAMES = Integer.getInteger("zenith.clientBench.frames", 3000);
	private static final int SETTLE_TICKS = 100;
	private static final int MAX_WAIT_TICKS = 2400;
	/** none | f3 | chat | creative | inventory */
	private static final String GUI = System.getProperty("zenith.clientBench.gui", "none");
	/** Blocks per tick to fly east at y=160 while measuring (0: stand still and turn the camera). */
	private static final double FLY = Double.parseDouble(System.getProperty("zenith.clientBench.fly", "0"));

	private enum Phase { WAIT_WORLD, WAIT_CHUNKS, SETTLE, MEASURE, DONE }

	private static Phase phase = Phase.WAIT_WORLD;
	private static int ticks;
	private static int maxVisible;
	private static int stableSince;
	private static int frame;
	private static long lastFrame;
	private static float yaw0;
	private static final long[] samples = new long[FRAMES];

	private ClientBenchmark() {
	}

	public static void onTick(Minecraft mc) {
		switch (phase) {
			case WAIT_WORLD -> {
				if (mc.level != null && mc.player != null) {
					long sinceStart = System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime();
					Zenith.LOGGER.info("[CBENCH] in world {} ms after JVM start", sinceStart);
					phase = Phase.WAIT_CHUNKS;
					ticks = 0;
				}
			}
			case WAIT_CHUNKS -> {
				ticks++;
				// chunks stream in from the integrated server: wait until the visible set stops growing for 5 s
				if (mc.player != null) mc.player.setYRot(ticks * 9.0F); // look around so every direction gets meshed
				int visible = mc.levelRenderer.visibleSections().size();
				if (ticks % 20 == 0) {
					Zenith.LOGGER.info("[CBENCH] t={} loadedChunks={} visibleSections={}", ticks, mc.level.getChunkSource().getLoadedChunksCount(), visible);
				}
				if (visible > maxVisible) {
					maxVisible = visible;
					stableSince = ticks;
				}
				// another renderer (Sodium) leaves vanilla's visible list empty: then give meshing a fixed 30 s
				boolean ready = maxVisible == 0 ? ticks > 600 && mc.levelRenderer.hasRenderedAllSections() : ticks - stableSince > 100 && mc.levelRenderer.hasRenderedAllSections();
				if (ready || ticks > MAX_WAIT_TICKS) {
					Zenith.LOGGER.info("[CBENCH] chunks ready after {} ticks, visibleSections={}, entities={}", ticks,
						mc.levelRenderer.visibleSections().size(), mc.level.getEntityCount());
					phase = Phase.SETTLE;
					ticks = 0;
				}
			}
			case SETTLE -> {
				if (Showcase.ENABLED) {
					if (Showcase.tick(mc)) {
						phase = Phase.DONE;
						mc.stop();
					}
					return;
				}
				if (ticks == 0) setupGui(mc);
				if (++ticks >= SETTLE_TICKS) {
					if (GUI.equals("tnt")) {
						var server = mc.getSingleplayerServer();
						int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ();
						server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
							"summon tnt " + px + " " + (py + 10) + " " + (pz + 32) + " {fuse:1}"));
					}
					phase = Phase.MEASURE;
					frame = -1;
					yaw0 = mc.player.getYRot();
					if (FLY > 0) {
						mc.player.getAbilities().mayfly = true;
						mc.player.getAbilities().flying = true;
						mc.player.setPos(mc.player.getX(), 160, mc.player.getZ());
						mc.player.setYRot(-90.0F);
						mc.player.setXRot(15.0F);
					}
				}
			}
			case MEASURE -> {
				if (FLY > 0 && mc.player != null) {
					mc.player.getAbilities().flying = true;
					mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
					mc.player.setPos(mc.player.getX() + FLY, 160, mc.player.getZ());
				}
			}
			default -> {
			}
		}
	}

	private static long renderedEntities;

	private static long gcCount0, gcTime0, alloc0;

	private static long[] gcTotals() {
		long c = 0, t = 0;
		for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			c += Math.max(0, gc.getCollectionCount());
			t += Math.max(0, gc.getCollectionTime());
		}
		return new long[] {c, t};
	}

	private static long allocated() {
		return ((com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean()).getCurrentThreadAllocatedBytes();
	}

	public static void onFrameEnd(Minecraft mc) {
		if (phase != Phase.MEASURE) return;
		if (frame == -1) {
			long[] g = gcTotals();
			gcCount0 = g[0];
			gcTime0 = g[1];
			alloc0 = allocated();
		}
		renderedEntities += mc.levelExtractor.getRenderedEntityCount();
		long now = System.nanoTime();
		if (frame >= 0) samples[frame] = now - lastFrame;
		lastFrame = now;
		frame++;
		if (mc.player != null && FLY <= 0 && !GUI.equals("tnt")) {
			mc.player.setYRot(yaw0 + frame * 0.25F);
			mc.player.setXRot(10.0F);
		}
		if (frame >= FRAMES) {
			phase = Phase.DONE;
			long[] s = samples.clone();
			Arrays.sort(s);
			double sum = 0;
			for (long v : s) sum += v;
			double avgMs = sum / s.length / 1e6;
			Zenith.LOGGER.info("[CBENCH] frames={} avgFps={} avg={} ms p50={} ms p99={} ms (1% low fps={}) max={} ms",
				s.length, String.format("%.1f", 1000.0 / avgMs), String.format("%.3f", avgMs), ms(s[s.length / 2]), ms(s[(int) (s.length * 0.99)]),
				String.format("%.1f", 1e9 / s[(int) (s.length * 0.99)]), ms(s[s.length - 1]));
			int over16 = 0, over33 = 0, over50 = 0;
			for (long v : s) {
				if (v > 16_666_667L) over16++;
				if (v > 33_333_333L) over33++;
				if (v > 50_000_000L) over50++;
			}
			Zenith.LOGGER.info("[CBENCH] stutter: {} frames > 16.7 ms, {} > 33 ms, {} > 50 ms; p99.9={} ms", over16, over33, over50,
				ms(s[(int) (s.length * 0.999)]));
			long[] g = gcTotals();
			Zenith.LOGGER.info("[CBENCH] gc during measure: {} collections, {} ms; render thread allocated {} KB/frame",
				g[0] - gcCount0, g[1] - gcTime0, String.format("%.1f", (allocated() - alloc0) / 1024.0 / FRAMES));
			Zenith.LOGGER.info("[CBENCH] entities={} avg rendered entities/frame={}", mc.level.getEntityCount(), String.format("%.1f", renderedEntities / (double) FRAMES));
			Zenith.LOGGER.info("[CBENCH] entity culling: graph={} ray={} rayNear={}", dev.zenith.client.util.EntityOcclusion.culled, dev.zenith.client.util.EntityOcclusion.rayCulled, dev.zenith.client.util.EntityOcclusion.rayCulledNear);
			if (Boolean.getBoolean("zenith.histo")) histogram();
			System.gc();
			Runtime rt = Runtime.getRuntime();
			Zenith.LOGGER.info("[CBENCH] heap used after GC: {} MB", (rt.totalMemory() - rt.freeMemory()) >> 20);
			InputBenchmark.run(mc);
			dev.zenith.util.Verify.report();
			mc.stop();
		}
	}

	private static void setupGui(Minecraft mc) {
		Zenith.LOGGER.info("[CBENCH] gui scenario: {}", GUI);
		switch (GUI) {
			case "f3" -> mc.debugEntries.setOverlayVisible(true);
			case "chat" -> {
				for (int i = 0; i < 100; i++) {
					mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal(
						"<Player" + (i % 7) + "> message number " + i + " with some longer text that will wrap across lines in the chat box \u00a7a colour \u00a7r and more words"));
				}
				mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
			}
			case "creative" -> {
				mc.gameMode.setLocalMode(net.minecraft.world.level.GameType.CREATIVE);
				mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true));
			}
			case "inventory" -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case "tnt" -> {
				// a 16x16x16 block of TNT 24 blocks in front of a creative player, lit in the middle at the start
				var server = mc.getSingleplayerServer();
				int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ();
				mc.player.setYRot(0.0F);
				server.execute(() -> {
					var src = server.createCommandSourceStack().withSuppressedOutput();
					var cmds = server.getCommands();
					cmds.performPrefixedCommand(src, "gamemode creative @a");
					cmds.performPrefixedCommand(src, "fill " + (px - 8) + " " + (py + 2) + " " + (pz + 24) + " " + (px + 7) + " " + (py + 17) + " " + (pz + 39) + " tnt");
				});
			}
			case "mobs" -> {
				// player sealed in a stone room (a base, a mine): 20 mobs inside in view, 300 outside behind the walls
				// in sections that were already meshed while the world loaded
				var server = mc.getSingleplayerServer();
				int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ();
				server.execute(() -> {
					var src = server.createCommandSourceStack().withSuppressedOutput();
					var cmds = server.getCommands();
					String tag = " {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b}";
					cmds.performPrefixedCommand(src, "fill " + (px - 7) + " " + (py - 1) + " " + (pz - 7) + " " + (px + 7) + " " + (py + 6) + " " + (pz + 7) + " stone hollow");
					for (int i = 0; i < 20; i++) {
						double a = i * Math.PI * 2 / 20;
						cmds.performPrefixedCommand(src, "summon pig " + (px + 0.5 + Math.cos(a) * 5) + " " + py + " " + (pz + 0.5 + Math.sin(a) * 5) + tag);
					}
					for (int i = 0; i < 300; i++) {
						double a = i * Math.PI * 2 / 60;
						int r = 16 + (i / 60) * 9;
						cmds.performPrefixedCommand(src, "execute positioned " + (px + (int) (Math.cos(a) * r)) + " 0 " + (pz + (int) (Math.sin(a) * r))
							+ " positioned over motion_blocking run summon zombie ~ ~ ~" + tag);
					}
				});
			}
			default -> {
			}
		}
	}

	private static void histogram() {
		try {
			String out = (String) ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
				"gcClassHistogram", new Object[] {new String[0]}, new String[] {String[].class.getName()});
			String[] lines = out.split("\\R");
			for (int i = 0; i < Math.min(lines.length, 60); i++) Zenith.LOGGER.info("[HISTO] {}", lines[i]);
		} catch (Exception e) {
			Zenith.LOGGER.warn("histogram failed", e);
		}
	}

	private static String ms(long nanos) {
		return String.format("%.3f", nanos / 1e6);
	}
}
