package dev.lodestar.mixin.world.explosions;

import dev.lodestar.util.BlockChangeCounter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Level.class)
public abstract class LevelMixin implements BlockChangeCounter {
	@Unique private long lodestar$changes;

	@Override
	public long lodestar$blockChanges() {
		return this.lodestar$changes;
	}

	@Override
	public void lodestar$bumpBlockChanges() {
		this.lodestar$changes++;
	}
}
