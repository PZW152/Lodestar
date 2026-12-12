package dev.lodestar.client.mixin.input.ime;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * IME conflict fix: while an input method is composing (Chinese/Japanese/Korean candidate text is showing),
 * the keys that drive the IME (Enter to commit, Backspace to edit, Esc to cancel, arrows to pick a candidate)
 * belong to the IME. Vanilla still hands them to the screen, so e.g. Enter both commits the candidate and sends
 * the half-typed chat message, and Esc cancels the composition and closes the chat. Key presses are now
 * swallowed while a composition is active; releases still pass so key state never gets stuck.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerImeMixin {
	@Shadow private @Nullable PreeditEvent lastPreeditEvent;
	@Shadow @Final private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
	private void lodestar$imeOwnsKeysWhileComposing(long handle, int action, KeyEvent event, CallbackInfo ci) {
		if (action != 0 && this.lastPreeditEvent != null && this.minecraft.gui.screen() != null
			&& handle != 0L && handle == this.minecraft.getWindow().handle()) {
			ci.cancel();
		}
	}
}
