package dev.lodestar.client.mixin.input.ime;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * IME fix: alt-tabbing away mid-composition leaves the candidate text drawn in the field forever (and swallows
 * keys, see KeyboardHandlerImeMixin). Losing focus now cancels the composition on both sides.
 */
@Mixin(Window.class)
public abstract class WindowFocusImeMixin {
	@Shadow
	public abstract long handle();

	@Inject(method = "onFocus", at = @At("HEAD"))
	private void lodestar$cancelCompositionOnFocusLoss(boolean focused, CallbackInfo ci) {
		if (focused) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.keyboardHandler != null) {
			SDLKeyboard.SDL_ClearComposition(this.handle());
			mc.keyboardHandler.textEditing(this.handle(), null);
		}
	}
}
