package dev.lodestar.client.mixin.render.background_fps;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla only throttles a minimized window or an AFK player. A window that is merely in the background
 * (alt-tabbed, game on a second monitor) keeps rendering at full speed, burning GPU/CPU and battery.
 * With the default "Inactivity FPS limit: AFK" option we also cap an unfocused window at 30 FPS.
 * Players who choose "Minimized" keep vanilla behaviour.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
	private static final int LODESTAR$UNFOCUSED_LIMIT = Integer.getInteger("lodestar.unfocusedFps", 30);

	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private Options options;

	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void lodestar$capUnfocused(CallbackInfoReturnable<Integer> cir) {
		if (this.options.inactivityFpsLimit().get() == InactivityFpsLimit.AFK && !this.minecraft.getWindow().isFocused()) {
			int limit = cir.getReturnValueI();
			if (limit > LODESTAR$UNFOCUSED_LIMIT) cir.setReturnValue(LODESTAR$UNFOCUSED_LIMIT);
		}
	}
}
