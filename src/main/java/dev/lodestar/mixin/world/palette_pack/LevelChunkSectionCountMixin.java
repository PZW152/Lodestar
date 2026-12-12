package dev.lodestar.mixin.world.palette_pack;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every section built from a loaded or generated chunk counts its blocks by state (air, fluids, random tickers). Vanilla
 * counted palette ids in a hash map, one hash update per block. Ids of a section palette are dense, so they are counted
 * in an array; the totals are sums, so visiting the states in palette order gives the same counts. Sections using the
 * global palette (very varied ones) keep the vanilla path.
 */
@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionCountMixin {
	@Redirect(method = "recalcBlockCounts", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/PalettedContainer;count(Lnet/minecraft/world/level/chunk/PalettedContainer$CountConsumer;)V"))
	private void lodestar$arrayCount(PalettedContainer<BlockState> states, PalettedContainer.CountConsumer<BlockState> output) {
		PalettedContainer.Data<BlockState> data = states.data;
		Palette<BlockState> palette = data.palette();
		int size = palette.getSize();
		if (size == 1 || size > 4096) {
			states.count(output);
			return;
		}
		int[] counts = new int[size];
		boolean[] outOfRange = new boolean[1];
		data.storage().getAll(id -> {
			if (id < counts.length) counts[id]++;
			else outOfRange[0] = true;
		});
		if (outOfRange[0]) {
			states.count(output);
			return;
		}
		for (int id = 0; id < size; id++) {
			if (counts[id] != 0) output.accept(palette.valueFor(id), counts[id]);
		}
	}
}
