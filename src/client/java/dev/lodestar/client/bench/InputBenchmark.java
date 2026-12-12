package dev.lodestar.client.bench;

import dev.lodestar.Lodestar;
import dev.lodestar.client.mixin.core.MinecraftInputAccessor;
import dev.lodestar.client.mixin.core.MouseHandlerAccessor;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Event;

/** Simulates one second of an 8000 Hz mouse: 8000 motion events (1 px each) pushed into SDL's queue. */
final class InputBenchmark {
	private InputBenchmark() {
	}

	static void run(Minecraft mc) {
		var handler = ((MinecraftInputAccessor) mc).lodestar$sdlEventHandler();
		var mouse = (MouseHandlerAccessor) mc.mouseHandler;
		int windowId = SDLVideo.SDL_GetWindowID(mc.getWindow().handle());
		long best = Long.MAX_VALUE;
		double xpos = 0, acc = 0;
		for (int round = 0; round < 20; round++) {
			handler.pollEvents(); // drain anything real
			mouse.lodestar$setIgnoreFirstMove(false);
			mouse.lodestar$setAccumulatedDX(0);
			try (SDL_Event ev = SDL_Event.calloc()) {
				for (int i = 1; i <= 8000; i++) {
					ev.motion().type(1024).windowID(windowId).x(100 + i * 0.01f).y(100).xrel(1).yrel(0);
					SDLEvents.SDL_PushEvent(ev);
				}
			}
			long t0 = System.nanoTime();
			handler.pollEvents();
			long t = System.nanoTime() - t0;
			best = Math.min(best, t);
			xpos = mouse.lodestar$xpos();
			acc = mouse.lodestar$accumulatedDX();
		}
		Lodestar.LOGGER.info("[INPUT] 8000 motion events: best dispatch {} us, final xpos={} accumulatedDX={} (focused={})",
			best / 1000, String.format("%.2f", xpos), String.format("%.1f", acc), mc.isWindowActive());
	}
}
