package dev.zenith.client.util;

import net.minecraft.client.gui.navigation.ScreenRectangle;

/** Implemented by GuiRenderState.Node via mixin. */
public interface GuiNodeBounds {
	/** Exactly vanilla's "any element on this stratum intersects r", from the packed bounds. */
	boolean zenith$anyIntersect(ScreenRectangle r);

	/** False only if no element on this node can intersect the rectangle (exact test still needed when true). */
	boolean zenith$mayIntersect(ScreenRectangle r);
}
