package dev.lodestar.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Zoom key (C by default, rebindable under Controls > Miscellaneous): hold to look through a 4x zoom like the
 * spyglass, without needing one; the mouse wheel changes the magnification (1.5x to 50x) while held. The view
 * eases in and out, and mouse sensitivity scales with the magnification so aiming stays steady.
 */
public final class Zoom {
	public static final KeyMapping KEY = new KeyMapping("key.lodestar.zoom", InputConstants.Type.KEYBOARD, 67, KeyMapping.Category.MISC);
	private static final double DEFAULT = 4.0, MIN = 1.5, MAX = 50.0;
	private static double target = DEFAULT;
	private static double factor = 1.0, oldFactor = 1.0;

	private Zoom() {
	}

	public static boolean active() {
		return KEY.isDown() && Minecraft.getInstance().gui.screen() == null;
	}

	/** Once per client tick: ease toward the wanted magnification. */
	public static void tick() {
		oldFactor = factor;
		double want = active() ? target : 1.0;
		if (!active()) target = DEFAULT;
		factor += (want - factor) * 0.5;
		if (Math.abs(factor - want) < 0.01) factor = want;
	}

	/** @return the current magnification, interpolated within the tick */
	public static double factor(float partialTicks) {
		return Mth.lerp(partialTicks, oldFactor, factor);
	}

	public static boolean zoomed() {
		return factor > 1.001 || oldFactor > 1.001;
	}

	/** @return whether the wheel event was used to change the magnification */
	public static boolean scroll(double amount) {
		if (!active() || amount == 0) return false;
		target = Math.clamp(target * Math.pow(1.25, Math.signum(amount)), MIN, MAX);
		return true;
	}
}
