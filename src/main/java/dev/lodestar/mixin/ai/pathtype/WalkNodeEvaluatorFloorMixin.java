package dev.lodestar.mixin.ai.pathtype;

import dev.lodestar.util.FloatableCache;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * getFloorLevel runs for every neighbour node a floating mob (villagers, most passive mobs) considers and checks the
 * fluid at that spot against a tag, a hash-set lookup each time: 7% of a busy server's tick in villager pathfinding.
 * The answer only depends on the fluid state and the bound tags, so it is cached on the fluid state.
 */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorFloorMixin {
	@Redirect(method = "getFloorLevel(Lnet/minecraft/core/BlockPos;)D", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean lodestar$cachedFloatable(FluidState state, TagKey<Fluid> tag) {
		return tag == FluidTags.ENTITY_FLOATABLE ? ((FloatableCache) (Object) state).lodestar$isEntityFloatable() : state.is(tag);
	}
}
