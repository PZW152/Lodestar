package dev.lodestar.client.mixin.input.zoom;

import dev.lodestar.client.util.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** Turning slows down with magnification, as with the spyglass. */
	@Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void lodestar$zoomSensitivity(LocalPlayer player, double xo, double yo) {
		double f = Zoom.zoomed() ? Zoom.factor(1.0F) : 1.0;
		player.turn(xo / f, yo / f);
	}

	/** While zooming, the wheel changes magnification instead of the hotbar slot. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void lodestar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (Zoom.scroll(yoffset)) ci.cancel();
	}
}
