package dev.lodestar.client.mixin.render.section_grid;

import dev.lodestar.client.util.GridCentre;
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

	@Unique private Object[] lodestar$values;
	/** Centre and floorMod(centre - radius, size) on each axis, swapped as one immutable object (see {@link GridCentre}):
	 * the visible range is exactly one grid wide, so a coordinate's slot is the base plus its offset from the low edge,
	 * wrapped once (no division). Four separate fields let a worker thread read a new centre with an old base during
	 * repositionCenter and land on the neighbouring section (caught by -Pverify in v0.20.0). */
	@Unique private GridCentre lodestar$centre;

	@Unique
	private void lodestar$setCentre() {
		int cx = this.centerSectionPos.x();
		int cz = this.centerSectionPos.z();
		this.lodestar$centre = new GridCentre(cx, cz,
			Math.floorMod(cx - this.radius, this.sectionGridSizeXZ), Math.floorMod(cz - this.radius, this.sectionGridSizeXZ));
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$flatten(CallbackInfo ci) {
		Object[] values = new Object[((RotatingSectionStorage<?>) (Object) this).size()];
		int i = 0;
		for (Object value : (RotatingSectionStorage<?>) (Object) this) values[i++] = value;
		this.lodestar$values = values;
		this.lodestar$setCentre();
	}

	@Inject(method = "repositionCenter", at = @At("RETURN"))
	private void lodestar$recenter(SectionPos newCenter, CallbackInfoReturnable<Boolean> cir) {
		this.lodestar$setCentre();
	}

	/**
	 * @author Lodestar
	 * @reason flat array and cached centre, see class comment
	 */
	@Overwrite
	@SuppressWarnings("unchecked")
	public @Nullable T getValue(final int sectionX, final int sectionY, final int sectionZ) {
		if (sectionY < this.minY || sectionY > this.maxY) return null;
		int r = this.radius;
		GridCentre c = this.lodestar$centre;
		int cx = c.cx();
		if (sectionX < cx - r || sectionX > cx + r) return null;
		int cz = c.cz();
		if (sectionZ < cz - r || sectionZ > cz + r) return null;
		int size = this.sectionGridSizeXZ;
		int x = c.baseX() + (sectionX - (cx - r));
		if (x >= size) x -= size;
		int z = c.baseZ() + (sectionZ - (cz - r));
		if (z >= size) z -= size;
		if (dev.lodestar.util.Verify.ENABLED) {
			int fx = x, fz = z;
			dev.lodestar.util.Verify.check("render.section_grid", fx == Math.floorMod(sectionX, size) && fz == Math.floorMod(sectionZ, size),
				() -> sectionX + "," + sectionZ + " -> " + fx + "," + fz);
		}
		return (T) this.lodestar$values[(z * this.sectionGridSizeY + (sectionY - this.minY)) * size + x];
	}
}
