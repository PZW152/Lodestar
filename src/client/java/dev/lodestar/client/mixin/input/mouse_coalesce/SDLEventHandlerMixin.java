package dev.lodestar.client.mixin.input.mouse_coalesce;

import com.mojang.blaze3d.platform.SDLEventHandler;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * High polling-rate mouse fix. A 4000-8000 Hz mouse produces up to 8000 motion events per second; vanilla wraps
 * every single one in a lambda and dispatches it through the task machinery, and each one recomputes input-type
 * state. Consecutive motion events for the same window are now merged into one: relative deltas are summed and
 * the last absolute position wins. MouseHandler only accumulates deltas (grabbed) or telescoping position
 * differences (ungrabbed) until the frame consumes them, so the camera ends up turned by exactly the same amount.
 * Ordering against clicks, keys and wheel is preserved because the merged move is flushed before any other event.
 */
@Mixin(SDLEventHandler.class)
public abstract class SDLEventHandlerMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private Window window;

	@Shadow protected abstract void handleKeyEvent(SDL_Event event);
	@Shadow protected abstract void handleTextEditingEvent(SDL_Event event);
	@Shadow protected abstract void handleTextInputEvent(SDL_Event event);
	@Shadow protected abstract void handleKeymapChangedEvent();
	@Shadow protected abstract void handleMouseButtonEvent(SDL_Event event);
	@Shadow protected abstract void handleMouseWheelEvent(SDL_Event event);
	@Shadow protected abstract void handleDropFileEvent(SDL_Event event);
	@Shadow protected abstract void handleDropBeginEvent();
	@Shadow protected abstract void handleDropCompleteEvent();

	/**
	 * @author Lodestar
	 * @reason coalesce mouse motion events
	 */
	@Overwrite
	public void pollEvents() {
		long moveWindow = 0L;
		boolean pendingMove = false;
		double x = 0, y = 0, dx = 0, dy = 0;
		try (SDL_Event event = SDL_Event.malloc()) {
			while (SDLEvents.SDL_PollEvent(event)) {
				int type = event.type();
				if (type == 1024) {
					SDL_MouseMotionEvent motion = event.motion();
					long handle = SDLEvents.SDL_GetWindowFromEvent(event);
					if (pendingMove && handle != moveWindow) {
						this.lodestar$dispatchMove(moveWindow, x, y, dx, dy);
						dx = dy = 0;
					}
					pendingMove = true;
					moveWindow = handle;
					x = motion.x();
					y = motion.y();
					dx += motion.xrel();
					dy += motion.yrel();
					continue;
				}
				if (pendingMove) {
					this.lodestar$dispatchMove(moveWindow, x, y, dx, dy);
					pendingMove = false;
					dx = dy = 0;
				}
				switch (type) {
					case 768, 769 -> this.handleKeyEvent(event);
					case 770 -> this.handleTextEditingEvent(event);
					case 771 -> this.handleTextInputEvent(event);
					case 772 -> this.handleKeymapChangedEvent();
					case 1025, 1026 -> this.handleMouseButtonEvent(event);
					case 1027 -> this.handleMouseWheelEvent(event);
					case 4096 -> this.handleDropFileEvent(event);
					case 4098 -> this.handleDropBeginEvent();
					case 4099 -> this.handleDropCompleteEvent();
					default -> this.window.handleEvent(event);
				}
			}
		}
		if (pendingMove) {
			this.lodestar$dispatchMove(moveWindow, x, y, dx, dy);
		}
	}

	private void lodestar$dispatchMove(long handle, double x, double y, double dx, double dy) {
		if (this.minecraft.isSameThread()) {
			this.minecraft.mouseHandler.onMove(handle, x, y, dx, dy);
		} else {
			this.minecraft.execute(() -> this.minecraft.mouseHandler.onMove(handle, x, y, dx, dy));
		}
	}
}
