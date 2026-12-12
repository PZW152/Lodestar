package dev.zenith.client.mixin.render.section_grid;

import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.core.SectionPos;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The render-section grid is looked up hundreds of thousands of times a frame (occlusion graph, dirty-section checks,
 * block-entity extraction). Each lookup dereferenced the centre SectionPos for the bounds check and then a wrapper
 * record around the value: two dependent cache misses before reaching the section. The values never change after
 * construction, so they are kept in a flat array next to the centre coordinates.
 */
@Mixin(RotatingSectionStorage.class)
public abstract class RotatingSectionStorageMixin<T extends RotatingSectionStorage.Value> {
	@Shadow @Final private int radius;
	@Shadow @Final private int minY;
	@Shadow @Final private int maxY;
	@Shadow @Final private int sectionGridSizeY;
	@Shadow @Final private int sectionGridSizeXZ;
	@Shadow private SectionPos centerSectionPos;

	@Unique private Object[] zenith$values;
	@Unique private int zenith$cx = Integer.MIN_VALUE;
	@Unique private int zenith$cz = Integer.MIN_VALUE;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void zenith$flatten(CallbackInfo ci) {
		Object[] values = new Object[((RotatingSectionStorage<?>) (Object) this).size()];
		int i = 0;
		for (Object value : (RotatingSectionStorage<?>) (Object) this) values[i++] = value;
		this.zenith$values = values;
		this.zenith$cx = this.centerSectionPos.x();
		this.zenith$cz = this.centerSectionPos.z();
	}

	@Inject(method = "repositionCenter", at = @At("RETURN"))
	private void zenith$recenter(SectionPos newCenter, CallbackInfoReturnable<Boolean> cir) {
		this.zenith$cx = this.centerSectionPos.x();
		this.zenith$cz = this.centerSectionPos.z();
	}

	/**
	 * @author Zenith
	 * @reason flat array and cached centre, see class comment
	 */
	@Overwrite
	@SuppressWarnings("unchecked")
	public @Nullable T getValue(final int sectionX, final int sectionY, final int sectionZ) {
		if (sectionY < this.minY || sectionY > this.maxY) return null;
		int r = this.radius;
		int cx = this.zenith$cx;
		if (sectionX < cx - r || sectionX > cx + r) return null;
		int cz = this.zenith$cz;
		if (sectionZ < cz - r || sectionZ > cz + r) return null;
		int size = this.sectionGridSizeXZ;
		int x = Math.floorMod(sectionX, size);
		int z = Math.floorMod(sectionZ, size);
		return (T) this.zenith$values[(z * this.sectionGridSizeY + (sectionY - this.minY)) * size + x];
	}
}
