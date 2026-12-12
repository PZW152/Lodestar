package dev.zenith.mixin.ai.brain_flat;

import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.schedule.Activity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every brain tick walked a TreeMap of HashMaps of LinkedHashSets twice (once to start stopped behaviours, once to
 * collect the running ones), creating several iterators and a list per mob per tick. Behaviours are only registered
 * when the brain is built, so the nesting is flattened into arrays once, in exactly the order vanilla iterates, and
 * rebuilt whenever a behaviour is added or removed. The activity check stays per (priority, activity) group, as in
 * vanilla, and running behaviours are still snapshotted before any of them ticks.
 */
@Mixin(Brain.class)
public abstract class BrainMixin<E extends LivingEntity> {
	@Shadow @Final private Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> availableBehaviorsByPriority;
	@Shadow @Final private Set<Activity> activeActivities;

	@Unique private BehaviorControl<? super E>[] zenith$behaviors;
	/** Start index of each (priority, activity) group in zenith$behaviors, plus a final sentinel. */
	@Unique private int[] zenith$groupStart;
	@Unique private Activity[] zenith$groupActivity;
	@Unique private BehaviorControl<? super E>[] zenith$running;
	@Unique private boolean zenith$runningInUse;

	@Inject(method = {"addActivity(Lnet/minecraft/world/entity/schedule/Activity;Lcom/google/common/collect/ImmutableList;Ljava/util/Set;Ljava/util/Set;)V", "removeAllBehaviors"}, at = @At("TAIL"))
	private void zenith$invalidate(CallbackInfo ci) {
		this.zenith$behaviors = null;
	}

	@Unique
	@SuppressWarnings("unchecked")
	private BehaviorControl<? super E>[] zenith$flat() {
		BehaviorControl<? super E>[] flat = this.zenith$behaviors;
		if (flat != null) return flat;
		int count = 0, groups = 0;
		for (Map<Activity, Set<BehaviorControl<? super E>>> byActivity : this.availableBehaviorsByPriority.values()) {
			for (Set<BehaviorControl<? super E>> set : byActivity.values()) {
				count += set.size();
				groups++;
			}
		}
		flat = new BehaviorControl[count];
		int[] starts = new int[groups + 1];
		Activity[] activities = new Activity[groups];
		int i = 0, g = 0;
		for (Map<Activity, Set<BehaviorControl<? super E>>> byActivity : this.availableBehaviorsByPriority.values()) {
			for (Map.Entry<Activity, Set<BehaviorControl<? super E>>> entry : byActivity.entrySet()) {
				starts[g] = i;
				activities[g++] = entry.getKey();
				for (BehaviorControl<? super E> behavior : entry.getValue()) flat[i++] = behavior;
			}
		}
		starts[g] = i;
		this.zenith$groupStart = starts;
		this.zenith$groupActivity = activities;
		this.zenith$running = new BehaviorControl[count];
		this.zenith$behaviors = flat;
		return flat;
	}

	/**
	 * @author Zenith
	 * @reason iterate flattened arrays, see class comment
	 */
	@Overwrite
	private void startEachNonRunningBehavior(final ServerLevel level, final E body) {
		long time = level.getGameTime();
		BehaviorControl<? super E>[] flat = this.zenith$flat();
		int[] starts = this.zenith$groupStart;
		Activity[] activities = this.zenith$groupActivity;
		for (int g = 0; g < activities.length; g++) {
			if (!this.activeActivities.contains(activities[g])) continue;
			for (int i = starts[g], end = starts[g + 1]; i < end; i++) {
				BehaviorControl<? super E> behavior = flat[i];
				if (behavior.getStatus() == Behavior.Status.STOPPED) {
					behavior.tryStart(level, body, time);
				}
			}
		}
	}

	/**
	 * @author Zenith
	 * @reason iterate flattened arrays, see class comment
	 */
	@Overwrite
	@SuppressWarnings("unchecked")
	private void tickEachRunningBehavior(final ServerLevel level, final E body) {
		long timestamp = level.getGameTime();
		BehaviorControl<? super E>[] flat = this.zenith$flat();
		// a behaviour's tick can reach back into this brain; only the outermost call borrows the shared buffer
		boolean borrow = !this.zenith$runningInUse;
		BehaviorControl<? super E>[] running = borrow ? this.zenith$running : new BehaviorControl[flat.length];
		int n = 0;
		for (BehaviorControl<? super E> behavior : flat) {
			if (behavior.getStatus() == Behavior.Status.RUNNING) running[n++] = behavior;
		}
		if (borrow) this.zenith$runningInUse = true;
		try {
			for (int i = 0; i < n; i++) {
				running[i].tickOrStop(level, body, timestamp);
			}
		} finally {
			if (borrow) {
				this.zenith$runningInUse = false;
				java.util.Arrays.fill(running, 0, n, null);
			}
		}
	}
}
