package dev.zenith.mixin.world.palette_pack;

import java.util.Arrays;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PaletteResize;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Saving a chunk re-packs every section's palette (only the states still in use, in order of first appearance), and
 * loading one with an oversized palette does the same. Vanilla looked every run of equal ids up in the new palette's
 * identity hash map, a hash probe on nearly every block of a varied section. Old ids are small dense integers, so
 * each one is looked up once and the answer kept in a table indexed by the old id: the new palette receives the same
 * states in the same order and the contents are identical.
 *
 * The 16 KB id buffer is only ever handed to a SimpleBitStorage constructor, which packs the first `size` values and
 * keeps nothing, so each thread reuses one buffer instead of allocating it for every section of every saved chunk
 * (the largest allocation of a flight: about 5 GB per 4,000 frames).
 */
@Mixin(PalettedContainer.class)
public abstract class PalettedContainerPackMixin {
	@org.spongepowered.asm.mixin.Unique
	private static final ThreadLocal<int[]> ZENITH$BUFFER = ThreadLocal.withInitial(() -> new int[4096]);

	/**
	 * @author Zenith
	 * @reason remap table instead of a hash probe per run, see class comment
	 */
	@Overwrite
	private static <T> int[] reencodeContents(final BitStorage storage, final Palette<T> oldPalette, final Palette<T> newPalette) {
		int size = storage.getSize();
		int[] buffer = ZENITH$BUFFER.get();
		if (buffer.length < size) {
			buffer = new int[size];
			ZENITH$BUFFER.set(buffer);
		}
		storage.unpack(buffer);
		PaletteResize<T> dummyResizer = PaletteResize.noResizeExpected();
		int[] remap = new int[Math.max(oldPalette.getSize(), 1)];
		Arrays.fill(remap, -1);
		for (int index = 0; index < size; index++) {
			int id = buffer[index];
			int mapped;
			if (id < remap.length) {
				mapped = remap[id];
				if (mapped < 0) {
					mapped = newPalette.idFor(oldPalette.valueFor(id), dummyResizer);
					remap[id] = mapped;
				}
			} else {
				// an id outside the palette: let the palette fail exactly as vanilla would
				mapped = newPalette.idFor(oldPalette.valueFor(id), dummyResizer);
			}
			buffer[index] = mapped;
		}
		return buffer;
	}
}
