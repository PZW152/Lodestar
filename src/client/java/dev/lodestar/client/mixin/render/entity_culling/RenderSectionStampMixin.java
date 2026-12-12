package dev.lodestar.client.mixin.render.entity_culling;

import dev.lodestar.client.util.SectionStamp;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionStampMixin implements SectionStamp {
	@Unique private int lodestar$stamp;

	@Override
	public int lodestar$stamp() {
		return this.lodestar$stamp;
	}

	@Override
	public void lodestar$setStamp(int stamp) {
		this.lodestar$stamp = stamp;
	}
}
