package dev.zenith.client.mixin.render.entity_culling;

import dev.zenith.client.util.SectionStamp;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionStampMixin implements SectionStamp {
	@Unique private int zenith$stamp;

	@Override
	public int zenith$stamp() {
		return this.zenith$stamp;
	}

	@Override
	public void zenith$setStamp(int stamp) {
		this.zenith$stamp = stamp;
	}
}
