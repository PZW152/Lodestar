package dev.zenith.mixin.core;

import dev.zenith.util.TagGeneration;
import net.minecraft.core.MappedRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MappedRegistry.class)
public abstract class MappedRegistryTagMixin {
	@Inject(method = "refreshTagsInHolders", at = @At("TAIL"))
	private void zenith$bumpTagGeneration(CallbackInfo ci) {
		TagGeneration.bump();
	}
}
