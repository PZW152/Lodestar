package dev.lodestar.client.mixin.render.dxgi_latency;

import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.backend.vulkan.D3D12GpuSurface;
import com.mojang.renderpearl.util.dx.dxgi.DXGISwapchain3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lower input latency with VSync. Vanilla lets DXGI queue up to 2 finished frames; with VSync on that is up to two
 * refresh intervals between reading the mouse and the image reaching the screen. With VSync (FIFO/MAILBOX) the
 * queue is limited to 1 frame, the equivalent of a driver "low latency mode". Uncapped (tearing) mode is unchanged.
 */
@Mixin(D3D12GpuSurface.class)
public abstract class D3D12GpuSurfaceLatencyMixin {
	@Shadow private @Nullable DXGISwapchain3 swapchain;
	@Shadow private GpuSurface.PresentMode mode;

	@Inject(method = "configure", at = @At("TAIL"))
	private void lodestar$lowLatency(GpuSurface.Configuration config, CallbackInfo ci) {
		if (this.swapchain != null) {
			this.swapchain.setMaximumLatency(this.mode == GpuSurface.PresentMode.IMMEDIATE ? 2 : 1);
		}
	}
}
