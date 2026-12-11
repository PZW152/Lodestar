package dev.zenith.client.mixin.render.biome_blend;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.zenith.client.util.BiomeBlend;
import dev.zenith.client.util.TintLayerSource;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * On a cache miss, the whole 16x16 layer is blended at once (see {@link BiomeBlend}) when the blend radius is 3 or
 * more, where it costs less than a handful of single-block blends. Every entry gets the value vanilla would compute
 * for it; the layer array is shared between threads exactly as before (racing writers store the same value).
 */
@Mixin(BlockTintCache.class)
public abstract class BlockTintCacheMixin implements TintLayerSource {
	@Unique private Level zenith$level;
	@Unique private ColorResolver zenith$resolver;

	@Override
	public void zenith$setLayerSource(Level level, ColorResolver resolver) {
		this.zenith$level = level;
		this.zenith$resolver = resolver;
	}

	@WrapOperation(method = "getColor", at = @At(value = "INVOKE", target = "Ljava/util/function/ToIntFunction;applyAsInt(Ljava/lang/Object;)I"))
	private int zenith$blendLayer(ToIntFunction<BlockPos> source, Object arg, Operation<Integer> original, @Local int[] layer) {
		Level level = this.zenith$level;
		if (level != null) {
			int dist = Minecraft.getInstance().options.biomeBlendRadius().get();
			if (dist >= 3) {
				BlockPos pos = (BlockPos) arg;
				BiomeBlend.fillLayer(level, this.zenith$resolver, SectionPos.blockToSectionCoord(pos.getX()), pos.getY(), SectionPos.blockToSectionCoord(pos.getZ()), dist, layer);
				int blended = layer[(pos.getZ() & 15) << 4 | (pos.getX() & 15)];
				if (dev.zenith.util.Verify.ENABLED) {
					int vanilla = original.call(source, arg);
					dev.zenith.util.Verify.check("render.biome_blend", vanilla == blended, () -> pos + " vanilla " + Integer.toHexString(vanilla) + " zenith " + Integer.toHexString(blended));
				}
				return blended;
			}
		}
		return original.call(source, arg);
	}
}
