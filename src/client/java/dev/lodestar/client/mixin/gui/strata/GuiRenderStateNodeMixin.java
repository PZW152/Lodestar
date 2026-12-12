package dev.lodestar.client.mixin.gui.strata;

import dev.lodestar.client.util.GuiNodeBounds;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the union of the bounds of every element on a GUI stratum, so most strata can be skipped in O(1). */
@Mixin(GuiRenderState.Node.class)
public abstract class GuiRenderStateNodeMixin implements GuiNodeBounds {
	@Unique private int lodestar$minX = Integer.MAX_VALUE, lodestar$minY = Integer.MAX_VALUE;
	@Unique private int lodestar$maxX = Integer.MIN_VALUE, lodestar$maxY = Integer.MIN_VALUE;

	/** Bounds of every element on this stratum as left, top, right, bottom, packed for a tight scan. */
	@Unique private int[] lodestar$rects = new int[64];
	@Unique private int lodestar$count;

	@Unique
	private void lodestar$include(Object state) {
		ScreenRectangle b = ((ScreenArea) state).bounds();
		if (b == null) return;
		int i = this.lodestar$count * 4;
		if (i == this.lodestar$rects.length) this.lodestar$rects = java.util.Arrays.copyOf(this.lodestar$rects, i * 2);
		int[] a = this.lodestar$rects;
		a[i] = b.left();
		a[i + 1] = b.top();
		a[i + 2] = b.right();
		a[i + 3] = b.bottom();
		this.lodestar$count++;
		if (b.left() < this.lodestar$minX) this.lodestar$minX = b.left();
		if (b.top() < this.lodestar$minY) this.lodestar$minY = b.top();
		if (b.right() > this.lodestar$maxX) this.lodestar$maxX = b.right();
		if (b.bottom() > this.lodestar$maxY) this.lodestar$maxY = b.bottom();
	}

	@Inject(method = {"addGuiElement", "addItem", "addText", "addPicturesInPictureState"}, at = @At("HEAD"))
	private void lodestar$track(@org.spongepowered.asm.mixin.injection.Coerce Object state, CallbackInfo ci) {
		this.lodestar$include(state);
	}

	@Override
	public boolean lodestar$anyIntersect(ScreenRectangle r) {
		int left = r.left(), top = r.top(), right = r.right(), bottom = r.bottom();
		if (!(this.lodestar$minX < right && this.lodestar$maxX > left && this.lodestar$minY < bottom && this.lodestar$maxY > top)) return false;
		int[] a = this.lodestar$rects;
		for (int i = 0, n = this.lodestar$count * 4; i < n; i += 4) {
			// ScreenRectangle.intersects(existing, r), field for field
			if (a[i] < right && a[i + 2] > left && a[i + 1] < bottom && a[i + 3] > top) return true;
		}
		return false;
	}

	@Override
	public boolean lodestar$mayIntersect(ScreenRectangle r) {
		// same strict test as ScreenRectangle.intersects, against the union box
		return this.lodestar$minX < r.right() && this.lodestar$maxX > r.left() && this.lodestar$minY < r.bottom() && this.lodestar$maxY > r.top();
	}
}
