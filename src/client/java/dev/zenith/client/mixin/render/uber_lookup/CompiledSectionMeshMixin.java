package dev.zenith.client.mixin.render.uber_lookup;

import dev.zenith.client.util.AllocationSlots;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CompiledSectionMesh.class)
public abstract class CompiledSectionMeshMixin implements AllocationSlots {
	@Unique private volatile Object[] zenith$slots = new Object[16];
	@Unique private volatile int zenith$slotVersion;

	@Override
	public int zenith$slotVersion() {
		return this.zenith$slotVersion;
	}

	@Override
	public Object zenith$getSlot(int id) {
		Object[] s = this.zenith$slots;
		return id < s.length ? s[id] : null;
	}

	@Override
	public synchronized void zenith$setSlot(int id, Object value) {
		Object[] s = this.zenith$slots;
		if (id >= s.length) {
			if (value == null) return;
			s = java.util.Arrays.copyOf(s, Math.max(id + 1, s.length * 2));
		} else {
			s = s.clone();
		}
		s[id] = value;
		this.zenith$slots = s;
		this.zenith$slotVersion++;
	}
}
