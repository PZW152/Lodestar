package dev.lodestar.client.util;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lodestar.Lodestar;
import dev.lodestar.client.mixin.core.MinecraftInputAccessor;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Integrated servers that are still writing the world to disk after the player left it. */
public final class PendingSaves {
	private static final List<MinecraftServer> PENDING = new CopyOnWriteArrayList<>();

	private PendingSaves() {
	}

	public static void add(MinecraftServer server) {
		PENDING.add(server);
	}

	public static boolean any() {
		PENDING.removeIf(MinecraftServer::isShutdown);
		return !PENDING.isEmpty();
	}

	/** Blocks until every background save has finished; on the render thread keeps the window alive meanwhile. */
	public static void awaitAll(String why) {
		if (!any()) return;
		long start = System.nanoTime();
		Minecraft mc = Minecraft.getInstance();
		boolean render = mc != null && mc.isSameThread() && RenderSystem.isOnRenderThread();
		for (MinecraftServer server : PENDING) {
			while (!server.isShutdown()) {
				if (render) {
					RenderSystem.pumpEvents(((MinecraftInputAccessor) mc).lodestar$sdlEventHandler());
					mc.renderFrame(false);
				} else {
					Thread.onSpinWait();
					try {
						Thread.sleep(2);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						return;
					}
				}
			}
		}
		PENDING.clear();
		Lodestar.LOGGER.info("Lodestar: waited {} ms for a background world save ({})", (System.nanoTime() - start) / 1_000_000, why);
	}
}
