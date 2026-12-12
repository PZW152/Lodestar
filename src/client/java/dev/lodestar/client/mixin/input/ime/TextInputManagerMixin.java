package dev.lodestar.client.mixin.input.ime;

import com.mojang.blaze3d.platform.TextInputManager;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * IME fix: stopping text input (text field unfocused, screen closed) cancels the OS composition, but no empty
 * editing event is guaranteed, so vanilla keeps the stale preedit and re-shows it as ghost text the next time a
 * screen opens (KeyboardHandler.resubmitLastPreeditEvent). Clear it whenever text input stops.
 */
@Mixin(TextInputManager.class)
public abstract class TextInputManagerMixin {
	@Shadow @Final private Window window;

	@Inject(method = "stopTextInput()V", at = @At("TAIL"))
	private void lodestar$clearStalePreedit(CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.keyboardHandler != null) {
			mc.keyboardHandler.textEditing(this.window.handle(), null);
		}
	}
}
