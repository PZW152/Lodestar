package dev.lodestar.client.mixin.render.entity_culling;

import dev.lodestar.client.util.EntityVisCache;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityVisCacheMixin implements EntityVisCache {
	@Unique private volatile long lodestar$visCheckedAt = Long.MIN_VALUE;
	@Unique private volatile int lodestar$visEpoch;
	@Unique private volatile boolean lodestar$visOccluded;
	@Unique private volatile boolean lodestar$visQueued;

	@Override
	public boolean lodestar$visQueued() {
		return this.lodestar$visQueued;
	}

	@Override
	public void lodestar$setVisQueued(boolean queued) {
		this.lodestar$visQueued = queued;
	}

	@Override
	public long lodestar$visCheckedAt() {
		return this.lodestar$visCheckedAt;
	}

	@Override
	public int lodestar$visEpoch() {
		return this.lodestar$visEpoch;
	}

	@Override
	public boolean lodestar$visOccluded() {
		return this.lodestar$visOccluded;
	}

	@Override
	public void lodestar$setVis(long checkedAt, int epoch, boolean occluded) {
		this.lodestar$visOccluded = occluded;
		this.lodestar$visEpoch = epoch;
		this.lodestar$visCheckedAt = checkedAt;
	}
}
