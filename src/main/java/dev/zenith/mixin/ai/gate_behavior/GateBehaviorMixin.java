package dev.zenith.mixin.ai.gate_behavior;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Gate behaviors (villager work, rest, idle, meet, panic, ... groups) are started and ticked for every villager,
 * piglin, axolotl, frog and so on every tick, and vanilla does it with 2-4 streams per call (pipeline objects,
 * lambdas, a mapping stage). These are the same steps as plain loops over the backing list: the same order, the same
 * lazily re-read statuses, the same short-circuit for RUN_ONE.
 */
@Mixin(GateBehavior.class)
public abstract class GateBehaviorMixin<E extends LivingEntity> {
	@Shadow @Final private Set<MemoryModuleType<?>> exitErasedMemories;
	@Shadow @Final private GateBehavior.OrderPolicy orderPolicy;
	@Shadow @Final private GateBehavior.RunningPolicy runningPolicy;
	@Shadow @Final private ShufflingList<BehaviorControl<? super E>> behaviors;
	@Shadow private Behavior.Status status;

	@Shadow
	private boolean hasRequiredMemories(E body) {
		throw new AssertionError();
	}

	@SuppressWarnings("unchecked")
	@org.spongepowered.asm.mixin.Unique
	private List<ShufflingList.WeightedEntry<BehaviorControl<? super E>>> zenith$list() {
		return ((ShufflingListAccessor<BehaviorControl<? super E>>) (Object) this.behaviors).zenith$entries();
	}

	/**
	 * @author Zenith
	 * @reason loop instead of stream pipeline
	 */
	@Overwrite
	public final boolean tryStart(final ServerLevel level, final E body, final long timestamp) {
		if (!this.hasRequiredMemories(body)) return false;
		this.status = Behavior.Status.RUNNING;
		this.orderPolicy.apply(this.behaviors);
		List<ShufflingList.WeightedEntry<BehaviorControl<? super E>>> list = this.zenith$list();
		boolean runOne = this.runningPolicy == GateBehavior.RunningPolicy.RUN_ONE;
		for (int i = 0, n = list.size(); i < n; i++) {
			BehaviorControl<? super E> goal = list.get(i).getData();
			if (goal.getStatus() == Behavior.Status.STOPPED && goal.tryStart(level, body, timestamp) && runOne) break;
		}
		return true;
	}

	/**
	 * @author Zenith
	 * @reason loop instead of stream pipeline
	 */
	@Overwrite
	public final void tickOrStop(final ServerLevel level, final E body, final long timestamp) {
		List<ShufflingList.WeightedEntry<BehaviorControl<? super E>>> list = this.zenith$list();
		for (int i = 0, n = list.size(); i < n; i++) {
			BehaviorControl<? super E> goal = list.get(i).getData();
			if (goal.getStatus() == Behavior.Status.RUNNING) goal.tickOrStop(level, body, timestamp);
		}
		for (int i = 0, n = list.size(); i < n; i++) {
			if (list.get(i).getData().getStatus() == Behavior.Status.RUNNING) return;
		}
		this.doStop(level, body, timestamp);
	}

	/**
	 * @author Zenith
	 * @reason loop instead of stream pipeline
	 */
	@Overwrite
	public final void doStop(final ServerLevel level, final E body, final long timestamp) {
		this.status = Behavior.Status.STOPPED;
		List<ShufflingList.WeightedEntry<BehaviorControl<? super E>>> list = this.zenith$list();
		for (int i = 0, n = list.size(); i < n; i++) {
			BehaviorControl<? super E> goal = list.get(i).getData();
			if (goal.getStatus() == Behavior.Status.RUNNING) goal.doStop(level, body, timestamp);
		}
		if (!this.exitErasedMemories.isEmpty()) {
			Brain<?> brain = body.getBrain();
			for (MemoryModuleType<?> memory : this.exitErasedMemories) brain.eraseMemory(memory);
		}
	}
}
