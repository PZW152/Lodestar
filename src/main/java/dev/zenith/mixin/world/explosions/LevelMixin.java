package dev.zenith.mixin.world.explosions;

import dev.zenith.util.BlockChangeCounter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Level.class)
public abstract class LevelMixin implements BlockChangeCounter {
	@Unique private long zenith$changes;

	@Override
	public long zenith$blockChanges() {
		return this.zenith$changes;
	}

	@Override
	public void zenith$bumpBlockChanges() {
		this.zenith$changes++;
	}
}
