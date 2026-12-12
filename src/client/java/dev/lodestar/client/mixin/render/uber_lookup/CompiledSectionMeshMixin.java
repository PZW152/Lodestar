package dev.lodestar.client.mixin.render.uber_lookup;

import dev.lodestar.client.util.AllocationSlots;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CompiledSectionMesh.class)
public abstract class CompiledSectionMeshMixin implements AllocationSlots {
	@Unique private volatile Object[] lodestar$slots = new Object[16];
	@Unique private volatile int lodestar$slotVersion;

	@Override
	public int lodestar$slotVersion() {
		return this.lodestar$slotVersion;
	}

	@Override
	public Object lodestar$getSlot(int id) {
		Object[] s = this.lodestar$slots;
		return id < s.length ? s[id] : null;
	}

	@Override
	public synchronized void lodestar$setSlot(int id, Object value) {
		Object[] s = this.lodestar$slots;
		if (id >= s.length) {
			if (value == null) return;
			s = java.util.Arrays.copyOf(s, Math.max(id + 1, s.length * 2));
		} else {
			s = s.clone();
		}
		s[id] = value;
		this.lodestar$slots = s;
		this.lodestar$slotVersion++;
	}
}
