package dev.zenith.client.mixin.render.ao_cache;

import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Ambient occlusion samples the light and shade of up to nine positions around every face, and neighbouring blocks
 * share most of them. Vanilla remembers only the last 100 positions in linked hash maps (with an eviction on almost
 * every insert); walking a section row by row touches more than 100 distinct positions per row, so most lookups of the
 * previous row had already been evicted and went back to the light engine's hash maps. This is a 4096-slot
 * direct-mapped cache per thread instead: same keys, same values, a slot is only replaced by a colliding position, and
 * it is invalidated in O(1) by a generation stamp when the section is done (where vanilla clears its maps).
 */
@Mixin(BlockModelLighter.Cache.class)
public abstract class BlockModelLighterCacheMixin {
	@Shadow private boolean enabled;

	@Unique private static final int SIZE = 4096;
	@Unique private final long[] zenith$lightKey = new long[SIZE];
	@Unique private final int[] zenith$lightValue = new int[SIZE];
	@Unique private final int[] zenith$lightStamp = new int[SIZE];
	@Unique private final long[] zenith$shadeKey = new long[SIZE];
	@Unique private final float[] zenith$shadeValue = new float[SIZE];
	@Unique private final int[] zenith$shadeStamp = new int[SIZE];
	@Unique private int zenith$generation = 1;

	@Unique
	private static int zenith$slot(long key) {
		long h = key * 0x9E3779B97F4A7C15L;
		return (int) (h >>> 52);
	}

	@Unique
	private final LightCoordsUtil.BrightnessGetter zenith$getter = (level, pos) -> {
		long key = pos.asLong();
		int slot = zenith$slot(key);
		int gen = this.zenith$generation;
		if (this.zenith$lightStamp[slot] == gen && this.zenith$lightKey[slot] == key) {
			return this.zenith$lightValue[slot];
		}
		int value = LightCoordsUtil.BrightnessGetter.DEFAULT.packedBrightness(level, pos);
		this.zenith$lightKey[slot] = key;
		this.zenith$lightValue[slot] = value;
		this.zenith$lightStamp[slot] = gen;
		return value;
	};

	/**
	 * @author Zenith
	 * @reason invalidate the direct-mapped cache by generation, see class comment
	 */
	@Overwrite
	public void disable() {
		this.enabled = false;
		if (++this.zenith$generation == 0) {
			java.util.Arrays.fill(this.zenith$lightStamp, 0);
			java.util.Arrays.fill(this.zenith$shadeStamp, 0);
			this.zenith$generation = 1;
		}
	}

	/**
	 * @author Zenith
	 * @reason direct-mapped cache, see class comment
	 */
	@Overwrite
	public int getLightCoords(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
		return LightCoordsUtil.getLightCoords(this.enabled ? this.zenith$getter : LightCoordsUtil.BrightnessGetter.DEFAULT, level, state, pos);
	}

	/**
	 * @author Zenith
	 * @reason direct-mapped cache, see class comment
	 */
	@Overwrite
	public float getShadeBrightness(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
		if (!this.enabled) return state.getShadeBrightness(level, pos);
		long key = pos.asLong();
		int slot = zenith$slot(key);
		int gen = this.zenith$generation;
		if (this.zenith$shadeStamp[slot] == gen && this.zenith$shadeKey[slot] == key) {
			return this.zenith$shadeValue[slot];
		}
		float brightness = state.getShadeBrightness(level, pos);
		this.zenith$shadeKey[slot] = key;
		this.zenith$shadeValue[slot] = brightness;
		this.zenith$shadeStamp[slot] = gen;
		return brightness;
	}
}
