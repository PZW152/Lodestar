package dev.zenith.mixin.ai.pathtype;

import dev.zenith.util.FloatableCache;
import dev.zenith.util.TagGeneration;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FluidState.class)
public abstract class FluidStateFloatableMixin implements FloatableCache {
	/** (tagGeneration &lt;&lt; 2) | 1 = not floatable, | 2 = floatable; 0 = unknown. */
	@Unique private volatile int zenith$floatable;

	@Override
	public boolean zenith$isEntityFloatable() {
		int gen = TagGeneration.get() & 0x3FFFFFFF;
		int flag = this.zenith$floatable;
		if (flag == 0 || (flag >>> 2) != gen) {
			flag = (gen << 2) | (((FluidState) (Object) this).is(FluidTags.ENTITY_FLOATABLE) ? 2 : 1);
			this.zenith$floatable = flag;
		}
		return (flag & 3) == 2;
	}
}
