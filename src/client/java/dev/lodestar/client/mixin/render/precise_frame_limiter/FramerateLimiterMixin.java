package dev.lodestar.client.mixin.render.precise_frame_limiter;

import dev.lodestar.client.util.HighResTimer;
import net.minecraft.client.FramerateLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The frame limiter's sleep on a high-resolution timer. See HighResTimer. */
@Mixin(FramerateLimiter.class)
public abstract class FramerateLimiterMixin {
	@Redirect(method = "limitDisplayFPS", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/LockSupport;parkNanos(J)V"))
	private static void lodestar$preciseSleep(long nanos) {
		HighResTimer.sleepNanos(nanos);
	}
}
