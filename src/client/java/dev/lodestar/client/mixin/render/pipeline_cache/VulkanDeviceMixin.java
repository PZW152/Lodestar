package dev.lodestar.client.mixin.render.pipeline_cache;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.lodestar.client.util.VkPipelineCacheStore;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDevice.class)
public abstract class VulkanDeviceMixin {
	@Shadow
	public abstract VkDevice vkDevice();

	@Inject(method = "close", at = @At("HEAD"))
	private void lodestar$savePipelineCache(CallbackInfo ci) {
		VkPipelineCacheStore.save(this.vkDevice());
	}
}
