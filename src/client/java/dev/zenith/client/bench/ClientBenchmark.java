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
				if (visible > maxVisible) {
					maxVisible = visible;
					stableSince = ticks;
				}
				if ((ticks - stableSince > 100 && mc.levelRenderer.hasRenderedAllSections()) || ticks > MAX_WAIT_TICKS) {
					Zenith.LOGGER.info("[CBENCH] chunks ready after {} ticks, visibleSections={}, entities={}", ticks,
						mc.levelRenderer.visibleSections().size(), mc.level.getEntityCount());
					phase = Phase.SETTLE;
					ticks = 0;
				}
			}
			case SETTLE -> {
				if (ticks == 0) setupGui(mc);
				if (++ticks >= SETTLE_TICKS) {
					phase = Phase.MEASURE;
					frame = -1;
					yaw0 = mc.player.getYRot();
				}
			}
			default -> {
			}
		}
	}

	public static void onFrameEnd(Minecraft mc) {
		if (phase != Phase.MEASURE) return;
		long now = System.nanoTime();
		if (frame >= 0) samples[frame] = now - lastFrame;
		lastFrame = now;
		frame++;
		if (mc.player != null) {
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
			default -> {
			}
		}
	}

	private static String ms(long nanos) {
		return String.format("%.3f", nanos / 1e6);
	}
}
