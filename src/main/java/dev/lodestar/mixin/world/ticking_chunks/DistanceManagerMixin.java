package dev.lodestar.mixin.world.ticking_chunks;

import dev.lodestar.util.SimulationStamp;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.SimulationChunkTracker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DistanceManager.class)
public abstract class DistanceManagerMixin implements SimulationStamp {
	@Shadow @Final private SimulationChunkTracker simulationChunkTracker;

	@Override
	public int lodestar$simulationStamp() {
		return ((SimulationStamp) this.simulationChunkTracker).lodestar$simulationStamp();
	}
}
