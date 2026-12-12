package dev.lodestar.mixin.world.ticking_chunks;

import dev.lodestar.util.SimulationStamp;
import net.minecraft.server.level.SimulationChunkTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SimulationChunkTracker.class)
public abstract class SimulationChunkTrackerMixin implements SimulationStamp {
	@Unique private int lodestar$stamp;

	@Inject(method = "setLevel", at = @At("HEAD"))
	private void lodestar$changed(long node, int level, CallbackInfo ci) {
		this.lodestar$stamp++;
	}

	@Override
	public int lodestar$simulationStamp() {
		return this.lodestar$stamp;
	}
}
