package dev.lodestar.client.mixin.render.uber_lookup;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import dev.lodestar.client.util.SlotMirroredMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every frame looks up the vertex and index allocation of every visible section mesh in every layer (thousands
 * of hash lookups per frame, ~11% of render-thread CPU, mostly cache misses). Allocations are now mirrored into
 * a slot array on the mesh itself (which the renderer has just touched), so the lookup is one array read. The
 * key type is CompiledSectionMesh with identity equality, so the backing identity map has the same semantics.
 */
@Mixin(UberGpuBuffer.class)
public abstract class UberGpuBufferMixin<T> {
	@Unique private static final AtomicInteger LODESTAR$IDS = new AtomicInteger();

	@Shadow @Final @Mutable private Map<T, TlsfAllocator.Allocation> allocationMap;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$slotMap(CallbackInfo ci) {
		this.allocationMap = new SlotMirroredMap<>(256, LODESTAR$IDS.getAndIncrement());
	}

	/**
	 * @author Lodestar
	 * @reason slot read instead of hash lookup
	 */
	@Overwrite
	public TlsfAllocator.@Nullable Allocation getAllocation(final T allocationKey) {
		return ((SlotMirroredMap<T, TlsfAllocator.Allocation>) this.allocationMap).fastGet(allocationKey);
	}
}
