package dev.zenith.client.mixin.render.entity_culling;

import dev.zenith.client.util.EntityVisCache;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityVisCacheMixin implements EntityVisCache {
	@Unique private long zenith$visCheckedAt = Long.MIN_VALUE;
	@Unique private int zenith$visEpoch;
	@Unique private boolean zenith$visOccluded;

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
		this.zenith$visCheckedAt = checkedAt;
		this.zenith$visEpoch = epoch;
		this.zenith$visOccluded = occluded;
	}
}
