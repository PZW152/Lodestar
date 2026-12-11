package dev.zenith.client.mixin.gui.strata;

import dev.zenith.client.util.GuiNodeBounds;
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
	@Unique private int zenith$minX = Integer.MAX_VALUE, zenith$minY = Integer.MAX_VALUE;
	@Unique private int zenith$maxX = Integer.MIN_VALUE, zenith$maxY = Integer.MIN_VALUE;

	/** Bounds of every element on this stratum as left, top, right, bottom, packed for a tight scan. */
	@Unique private int[] zenith$rects = new int[64];
	@Unique private int zenith$count;

	@Unique
	private void zenith$include(Object state) {
		ScreenRectangle b = ((ScreenArea) state).bounds();
		if (b == null) return;
		int i = this.zenith$count * 4;
		if (i == this.zenith$rects.length) this.zenith$rects = java.util.Arrays.copyOf(this.zenith$rects, i * 2);
		int[] a = this.zenith$rects;
		a[i] = b.left();
		a[i + 1] = b.top();
		a[i + 2] = b.right();
		a[i + 3] = b.bottom();
		this.zenith$count++;
		if (b.left() < this.zenith$minX) this.zenith$minX = b.left();
		if (b.top() < this.zenith$minY) this.zenith$minY = b.top();
		if (b.right() > this.zenith$maxX) this.zenith$maxX = b.right();
		if (b.bottom() > this.zenith$maxY) this.zenith$maxY = b.bottom();
	}

	@Inject(method = {"addGuiElement", "addItem", "addText", "addPicturesInPictureState"}, at = @At("HEAD"))
	private void zenith$track(@org.spongepowered.asm.mixin.injection.Coerce Object state, CallbackInfo ci) {
		this.zenith$include(state);
	}

	@Override
	public boolean zenith$anyIntersect(ScreenRectangle r) {
		int left = r.left(), top = r.top(), right = r.right(), bottom = r.bottom();
		if (!(this.zenith$minX < right && this.zenith$maxX > left && this.zenith$minY < bottom && this.zenith$maxY > top)) return false;
		int[] a = this.zenith$rects;
		for (int i = 0, n = this.zenith$count * 4; i < n; i += 4) {
			// ScreenRectangle.intersects(existing, r), field for field
			if (a[i] < right && a[i + 2] > left && a[i + 1] < bottom && a[i + 3] > top) return true;
		}
		return false;
	}

	@Override
	public boolean zenith$mayIntersect(ScreenRectangle r) {
		// same strict test as ScreenRectangle.intersects, against the union box
		return this.zenith$minX < r.right() && this.zenith$maxX > r.left() && this.zenith$minY < r.bottom() && this.zenith$maxY > r.top();
	}
}
