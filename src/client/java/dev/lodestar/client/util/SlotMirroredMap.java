package dev.lodestar.client.util;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

/**
 * Identity map that mirrors every entry into a slot on the key object, so the hot read path is one field read.
 * The map stays the source of truth for iteration, size and non-slot keys.
 */
public final class SlotMirroredMap<K, V> extends Reference2ObjectOpenHashMap<K, V> {
	private final int id;

	public SlotMirroredMap(int capacity, int id) {
		super(capacity);
		this.id = id;
	}

	@Override
	public V put(K key, V value) {
		V old = super.put(key, value);
		if (key instanceof AllocationSlots s) s.lodestar$setSlot(this.id, value);
		return old;
	}

	@Override
	public V remove(Object key) {
		V old = super.remove(key);
		if (key instanceof AllocationSlots s) s.lodestar$setSlot(this.id, null);
		return old;
	}

	@Override
	public void clear() {
		for (K key : this.keySet()) {
			if (key instanceof AllocationSlots s) s.lodestar$setSlot(this.id, null);
		}
		super.clear();
	}

	@SuppressWarnings("unchecked")
	public V fastGet(Object key) {
		if (key instanceof AllocationSlots s) {
			V v = (V) s.lodestar$getSlot(this.id);
			if (dev.lodestar.util.Verify.ENABLED) {
				V m = super.get(key);
				dev.lodestar.util.Verify.check("render.uber_lookup", m == v, () -> "slot=" + v + " map=" + m);
			}
			return v;
		}
		return super.get(key);
	}
}
