package dev.lodestar.client.mixin.render.dxgi_blit_targets;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.D3D12GpuSurface;
import com.mojang.renderpearl.util.dx.d3d12.D3D12Device;
import com.mojang.renderpearl.util.dx.d3d12.D3D12HeapProperties;
import com.mojang.renderpearl.util.dx.d3d12.D3D12Resource;
import com.mojang.renderpearl.util.dx.d3d12.D3D12ResourceDesc;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * DXGI presentation race. On Windows the Vulkan frame is blitted into a texture shared with D3D12, and a D3D12
 * queue copies it into the DXGI back buffer after waiting for Vulkan. Nothing makes the next Vulkan blit wait for
 * that copy, and there is only ONE shared texture: with VSync the copy into a back buffer can stall until the
 * buffer leaves the screen, while Vulkan already overwrites the shared texture with the next frame (wrong or
 * half-and-half frames despite VSync). The code already indexes shared textures by back-buffer index modulo
 * their count, so one shared texture per back buffer (3) removes the hazard; each is reused only after DXGI has
 * cycled through all back buffers, the same guarantee vanilla relies on for its per-buffer command allocators.
 */
@Mixin(D3D12GpuSurface.class)
public abstract class D3D12GpuSurfaceMixin {
	@Shadow @Final private List<D3D12Resource> d3dBlitTargets;
	@Shadow @Final private List<D3D12Resource> dxImagesToClose;

	@WrapOperation(method = "configure", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/util/dx/d3d12/D3D12Device;createCommittedResource(Lcom/mojang/renderpearl/util/dx/d3d12/D3D12HeapProperties;ILcom/mojang/renderpearl/util/dx/d3d12/D3D12ResourceDesc;I)Lcom/mojang/renderpearl/util/dx/d3d12/D3D12Resource;"))
	private D3D12Resource lodestar$onePerBackBuffer(D3D12Device device, D3D12HeapProperties heap, int heapFlags, D3D12ResourceDesc desc, int state, Operation<D3D12Resource> original) {
		for (int i = 0; i < 2; i++) {
			D3D12Resource extra = original.call(device, heap, heapFlags, desc, state);
			this.d3dBlitTargets.add(extra);
			this.dxImagesToClose.add(extra);
		}
		return original.call(device, heap, heapFlags, desc, state); // vanilla adds this one itself
	}
}
