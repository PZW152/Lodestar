package dev.lodestar.mixin.world.palette_no_lock;

import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every chunk section's block and biome storage carries its own debug "two threads wrote at once" detector:
 * a Semaphore, a ReentrantLock and their sync objects, ~128 bytes each, ~66 MB for a 24-chunk view distance with the
 * integrated server, plus four atomic operations around every block write. Same as Lithium's chunk.no_locking:
 * the check is gone and all containers share one unused detector.
 */
@Mixin(PalettedContainer.class)
public abstract class PalettedContainerMixin {
	@Unique private static final ThreadingDetector LODESTAR$SHARED = new ThreadingDetector("PalettedContainer");

	@Redirect(method = "<init>*", at = @At(value = "NEW", target = "(Ljava/lang/String;)Lnet/minecraft/util/ThreadingDetector;"), require = 1, allow = 64)
	private ThreadingDetector lodestar$shared(String name) {
		return LODESTAR$SHARED;
	}

	/**
	 * @author Lodestar
	 * @reason debug-only lock, see class comment
	 */
	@Overwrite
	public void acquire() {
	}

	/**
	 * @author Lodestar
	 * @reason debug-only lock, see class comment
	 */
	@Overwrite
	public void release() {
	}
}
