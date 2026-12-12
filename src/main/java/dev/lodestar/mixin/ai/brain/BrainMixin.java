package dev.lodestar.mixin.ai.brain;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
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
 * Vanilla walks TreeMap&lt;priority, HashMap&lt;Activity, LinkedHashSet&lt;Behavior&gt;&gt;&gt; twice per mob per tick
 * (once to start behaviors, once to collect running ones into a fresh list). The structure only changes when
 * activities are added or behaviors are cleared, so we flatten it into parallel arrays in exactly the same
 * iteration order and rebuild only when it changes.
 */
@Mixin(Brain.class)
public abstract class BrainMixin<E extends LivingEntity> {
	@Shadow @Final private Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> availableBehaviorsByPriority;
	@Shadow @Final private Set<Activity> activeActivities;

	@Unique private Activity[] lodestar$activities;
	@Unique private boolean[] lodestar$groupStart;
	@Unique private BehaviorControl<? super E>[] lodestar$behaviors;

	@Inject(method = "addActivity", at = @At("TAIL"))
	private void lodestar$invalidateOnAdd(CallbackInfo ci) {
		this.lodestar$behaviors = null;
	}

	@Inject(method = "removeAllBehaviors", at = @At("TAIL"))
	private void lodestar$invalidateOnClear(CallbackInfo ci) {
		this.lodestar$behaviors = null;
	}

	@SuppressWarnings("unchecked")
	@Unique
	private BehaviorControl<? super E>[] lodestar$flat() {
		BehaviorControl<? super E>[] flat = this.lodestar$behaviors;
		if (flat == null) {
			ArrayList<Activity> acts = new ArrayList<>();
			ArrayList<BehaviorControl<? super E>> behaviors = new ArrayList<>();
			ArrayList<Boolean> starts = new ArrayList<>();
			for (Map<Activity, Set<BehaviorControl<? super E>>> byActivity : this.availableBehaviorsByPriority.values()) {
				for (Map.Entry<Activity, Set<BehaviorControl<? super E>>> entry : byActivity.entrySet()) {
					boolean first = true;
					for (BehaviorControl<? super E> behavior : entry.getValue()) {
						starts.add(first);
						first = false;
						acts.add(entry.getKey());
						behaviors.add(behavior);
					}
				}
			}
			this.lodestar$activities = acts.toArray(new Activity[0]);
			boolean[] gs = new boolean[starts.size()];
			for (int i = 0; i < gs.length; i++) gs[i] = starts.get(i);
			this.lodestar$groupStart = gs;
			flat = behaviors.toArray(new BehaviorControl[0]);
			this.lodestar$behaviors = flat;
		}
		return flat;
	}

	/**
	 * @author Lodestar
	 * @reason flat array instead of nested map iteration
	 */
	@Overwrite
	public List<BehaviorControl<? super E>> getRunningBehaviors() {
		List<BehaviorControl<? super E>> running = new ObjectArrayList<>();
		for (BehaviorControl<? super E> behavior : this.lodestar$flat()) {
			if (behavior.getStatus() == Behavior.Status.RUNNING) running.add(behavior);
		}
		return running;
	}

	/**
	 * @author Lodestar
	 * @reason flat array instead of nested map iteration; same order, same live activity check
	 */
	@Overwrite
	private void startEachNonRunningBehavior(final ServerLevel level, final E body) {
		long time = level.getGameTime();
		BehaviorControl<? super E>[] behaviors = this.lodestar$flat();
		Activity[] acts = this.lodestar$activities;
		boolean[] groupStart = this.lodestar$groupStart;
		boolean active = false;
		for (int i = 0; i < behaviors.length; i++) {
			// vanilla checks activity membership once per (priority, activity) group, before iterating its behaviors
			if (groupStart[i]) active = this.activeActivities.contains(acts[i]);
			if (active) {
				BehaviorControl<? super E> behavior = behaviors[i];
				if (behavior.getStatus() == Behavior.Status.STOPPED) {
					behavior.tryStart(level, body, time);
				}
			}
			if (this.lodestar$behaviors != behaviors) return; // structure changed mid-iteration (vanilla would throw CME)
		}
	}
}
