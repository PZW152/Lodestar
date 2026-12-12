package dev.lodestar.client.mixin.render.ao_cache;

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
	@Unique private final long[] lodestar$lightKey = new long[SIZE];
	@Unique private final int[] lodestar$lightValue = new int[SIZE];
	@Unique private final int[] lodestar$lightStamp = new int[SIZE];
	@Unique private final long[] lodestar$shadeKey = new long[SIZE];
	@Unique private final float[] lodestar$shadeValue = new float[SIZE];
	@Unique private final int[] lodestar$shadeStamp = new int[SIZE];
	@Unique private int lodestar$generation = 1;

	@Unique
	private static int lodestar$slot(long key) {
		long h = key * 0x9E3779B97F4A7C15L;
		return (int) (h >>> 52);
	}

	@Unique
	private final LightCoordsUtil.BrightnessGetter lodestar$getter = (level, pos) -> {
		long key = pos.asLong();
		int slot = lodestar$slot(key);
		int gen = this.lodestar$generation;
		if (this.lodestar$lightStamp[slot] == gen && this.lodestar$lightKey[slot] == key) {
			return this.lodestar$lightValue[slot];
		}
		int value = LightCoordsUtil.BrightnessGetter.DEFAULT.packedBrightness(level, pos);
		this.lodestar$lightKey[slot] = key;
		this.lodestar$lightValue[slot] = value;
		this.lodestar$lightStamp[slot] = gen;
		return value;
	};

	/**
	 * @author Lodestar
	 * @reason invalidate the direct-mapped cache by generation, see class comment
	 */
	@Overwrite
	public void disable() {
		this.enabled = false;
		if (++this.lodestar$generation == 0) {
			java.util.Arrays.fill(this.lodestar$lightStamp, 0);
			java.util.Arrays.fill(this.lodestar$shadeStamp, 0);
			this.lodestar$generation = 1;
		}
	}

	/**
	 * @author Lodestar
	 * @reason direct-mapped cache, see class comment
	 */
	@Overwrite
	public int getLightCoords(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
		return LightCoordsUtil.getLightCoords(this.enabled ? this.lodestar$getter : LightCoordsUtil.BrightnessGetter.DEFAULT, level, state, pos);
	}

	/**
	 * @author Lodestar
	 * @reason direct-mapped cache, see class comment
	 */
	@Overwrite
	public float getShadeBrightness(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
		if (!this.enabled) return state.getShadeBrightness(level, pos);
		long key = pos.asLong();
		int slot = lodestar$slot(key);
		int gen = this.lodestar$generation;
		if (this.lodestar$shadeStamp[slot] == gen && this.lodestar$shadeKey[slot] == key) {
			return this.lodestar$shadeValue[slot];
		}
		float brightness = state.getShadeBrightness(level, pos);
		this.lodestar$shadeKey[slot] = key;
		this.lodestar$shadeValue[slot] = brightness;
		this.lodestar$shadeStamp[slot] = gen;
		return brightness;
	}
}
