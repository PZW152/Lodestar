package dev.zenith.client.mixin.render.entity_culling;

import dev.zenith.client.util.EntityVisCache;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityVisCacheMixin implements EntityVisCache {
	@Unique private volatile long zenith$visCheckedAt = Long.MIN_VALUE;
	@Unique private volatile int zenith$visEpoch;
	@Unique private volatile boolean zenith$visOccluded;
	@Unique private volatile boolean zenith$visQueued;

	@Override
	public boolean zenith$visQueued() {
		return this.zenith$visQueued;
	}

	@Override
	public void zenith$setVisQueued(boolean queued) {
		this.zenith$visQueued = queued;
	}

	@Override
	public long zenith$visCheckedAt() {
		return this.zenith$visCheckedAt;
	}

	@Override
	public int zenith$visEpoch() {
		return this.zenith$visEpoch;
	}

	@Override
	public boolean zenith$visOccluded() {
		return this.zenith$visOccluded;
	}

	@Override
	public void zenith$setVis(long checkedAt, int epoch, boolean occluded) {
		this.zenith$visOccluded = occluded;
		this.zenith$visEpoch = epoch;
		this.zenith$visCheckedAt = checkedAt;
	}
}
