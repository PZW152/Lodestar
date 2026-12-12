package dev.lodestar.client.mixin.render.pipeline_cache;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import dev.lodestar.client.util.VkPipelineCacheStore;
import java.nio.LongBuffer;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Compiles every pipeline through the persistent VkPipelineCache instead of VK_NULL_HANDLE. */
@Mixin(VulkanRenderPipeline.class)
public abstract class VulkanRenderPipelineMixin {
	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCreateGraphicsPipelines(Lorg/lwjgl/vulkan/VkDevice;JLorg/lwjgl/vulkan/VkGraphicsPipelineCreateInfo$Buffer;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"))
	private static int lodestar$useCache(VkDevice device, long pipelineCache, VkGraphicsPipelineCreateInfo.Buffer infos, VkAllocationCallbacks allocator, LongBuffer out, Operation<Integer> original) {
		long cache = pipelineCache != 0L ? pipelineCache : VkPipelineCacheStore.get(device);
		long t0 = System.nanoTime();
		int r = original.call(device, cache, infos, allocator, out);
		VkPipelineCacheStore.recordCompile(System.nanoTime() - t0);
		return r;
	}
}
