package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/** MC-79545: above level ~238 million the XP needed for the next level overflows to a negative int and the bar vanishes. */
@Mixin(Player.class)
public abstract class XpOverflowMixin {
	@Shadow public int experienceLevel;

	/**
	 * @author Lodestar
	 * @reason same formula in long arithmetic, clamped (identical for every level below the overflow)
	 */
	@Overwrite
	public int getXpNeededForNextLevel() {
		long level = this.experienceLevel;
		long needed = level >= 30 ? 112L + (level - 30L) * 9L : level >= 15 ? 37L + (level - 15L) * 5L : 7L + level * 2L;
		return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, needed));
	}
}
