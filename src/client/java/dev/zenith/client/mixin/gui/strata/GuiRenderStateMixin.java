package dev.zenith.client.mixin.gui.strata;

import dev.zenith.client.util.GuiNodeBounds;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * GUI layering: every element added to the frame walks the strata from the top down and tests its rectangle
 * against every element already on each stratum (O(n^2) per frame; chat, F3, inventories and tooltips add
 * hundreds of elements). A stratum whose union box misses the rectangle cannot contain an intersecting element,
 * so it is skipped without touching its lists; otherwise the same test runs over the stratum's bounds packed into
 * one int array (no list walking, no record field loads). Same node is chosen (checked under -Pverify).
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin {
	@Shadow @Final private List<GuiRenderState.Node> strata;
	@Shadow private GuiRenderState.Node current;

	@Shadow
	protected abstract void up();

	@Shadow
	protected abstract boolean hasIntersection(ScreenRectangle bounds, List<? extends net.minecraft.client.renderer.state.gui.ScreenArea> states);

	private boolean zenith$exact(GuiRenderState.Node node, ScreenRectangle bounds) {
		return this.hasIntersection(bounds, node.elementStates)
			|| this.hasIntersection(bounds, node.itemStates)
			|| this.hasIntersection(bounds, node.textStates)
			|| this.hasIntersection(bounds, node.picturesInPictureStates);
	}

	/**
	 * @author Zenith
	 * @reason union-box rejection before the per-element scan
	 */
	@Overwrite
	private void navigateToAboveHighestElementWithIntersectingBounds(final ScreenRectangle bounds) {
		GuiRenderState.Node node = this.strata.getLast();
		while (node.up != null) {
			node = node.up;
		}
		boolean found = false;
		while (!found) {
			found = ((GuiNodeBounds) node).zenith$anyIntersect(bounds);
			if (dev.zenith.util.Verify.ENABLED) {
				boolean v = this.zenith$exact(node, bounds);
				boolean f = found;
				dev.zenith.util.Verify.check("gui.strata", v == f, () -> bounds + " vanilla=" + v + " zenith=" + f);
			}
			if (node.parent == null) {
				break;
			}
			if (!found) {
				node = node.parent;
			}
		}
		this.current = node;
		if (found) {
			this.up();
		}
	}
}
