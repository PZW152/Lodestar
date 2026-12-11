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

	@Unique
	private void zenith$include(Object state) {
		ScreenRectangle b = ((ScreenArea) state).bounds();
		if (b == null) return;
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
	public boolean zenith$mayIntersect(ScreenRectangle r) {
		// same strict test as ScreenRectangle.intersects, against the union box
		return this.zenith$minX < r.right() && this.zenith$maxX > r.left() && this.zenith$minY < r.bottom() && this.zenith$maxY > r.top();
	}
}
