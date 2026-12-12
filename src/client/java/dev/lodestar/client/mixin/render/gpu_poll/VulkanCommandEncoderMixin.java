package dev.lodestar.client.mixin.render.gpu_poll;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every frame the staged vertex buffer pool asks, for each buffer set still in flight, whether the GPU has finished
 * with it: a wait on the submit timeline semaphore with a zero timeout, which on Windows drivers goes through the
 * kernel's wait path. Reading the timeline's current value answers the same question (the timeline only moves forward
 * and submit N signals value N) without a wait. Non-zero timeouts and every other case keep the vanilla wait.
 */
@Mixin(VulkanCommandEncoder.class)
public abstract class VulkanCommandEncoderMixin {
	@Shadow @Final private VulkanDevice device;
	@Shadow @Final private long submitSemaphore;
	@Shadow private long completedSubmitIndex;
	@Shadow private long currentSubmitIndex;

	@Inject(method = "awaitSubmitCompletion", at = @At("HEAD"), cancellable = true)
	private void lodestar$pollWithoutWaiting(long submitIndex, long timeoutNS, CallbackInfoReturnable<Boolean> cir) {
		if (timeoutNS != 0L || this.completedSubmitIndex >= submitIndex || submitIndex >= this.currentSubmitIndex) return;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			java.nio.LongBuffer value = stack.mallocLong(1);
			if (VK12.vkGetSemaphoreCounterValue(this.device.vkDevice(), this.submitSemaphore, value) != 0) return;
			boolean completed = value.get(0) >= submitIndex;
			if (completed) this.completedSubmitIndex = submitIndex;
			cir.setReturnValue(completed);
		}
	}
}
