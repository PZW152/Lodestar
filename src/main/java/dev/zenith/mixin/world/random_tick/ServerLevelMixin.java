package dev.zenith.mixin.world.random_tick;

import dev.zenith.util.RandomTickMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Random ticks visit only the sections whose bit is set in the chunk's random-tick mask instead of loading every
 * section object of every ticking chunk (on a normal world ~90% of them hold nothing that random-ticks). The mask is
 * re-read before every section, so a random tick that changes another section of the same chunk is seen exactly as
 * vanilla's per-section check would see it; the random number sequence is unchanged.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Shadow
	public abstract void tickPrecipitation(BlockPos pos);

	/**
	 * @author Zenith
	 * @reason skip non-ticking sections via the chunk's mask, see class comment
	 */
	@Overwrite
	public void tickChunk(final LevelChunk chunk, final int tickSpeed) {
		ServerLevel self = (ServerLevel) (Object) this;
		RandomSource random = self.getRandom();
		ChunkPos chunkPos = chunk.getPos();
		int minX = chunkPos.getMinBlockX();
		int minZ = chunkPos.getMinBlockZ();
		ProfilerFiller profiler = Profiler.get();
		profiler.push("iceandsnow");

		for (int i = 0; i < tickSpeed; i++) {
			if (random.nextInt(48) == 0) {
				this.tickPrecipitation(self.getBlockRandomPos(minX, 0, minZ, 15));
			}
		}

		profiler.popPush("tickBlocks");
		if (tickSpeed > 0) {
			LevelChunkSection[] sections = chunk.getSections();
			RandomTickMask mask = (RandomTickMask) chunk;
			boolean useMask = mask.zenith$tickMaskValid();

			for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
				if (useMask) {
					long rest = mask.zenith$tickMask() & (-1L << sectionIndex);
					if (dev.zenith.util.Verify.ENABLED) {
						int next = rest == 0L ? sections.length : Long.numberOfTrailingZeros(rest);
						for (int k = sectionIndex; k <= Math.min(next, sections.length - 1); k++) {
							boolean bit = k == next;
							int kk = k;
							dev.zenith.util.Verify.check("world.random_tick", bit == sections[k].isRandomlyTicking(), () -> "section " + kk + " of " + chunkPos);
						}
					}
					if (rest == 0L) break;
					sectionIndex = Long.numberOfTrailingZeros(rest);
				}
				LevelChunkSection section = sections[sectionIndex];
				if (section.isRandomlyTicking()) {
					int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
					int minYInSection = SectionPos.sectionToBlockCoord(sectionY);

					// per-position bit set (kept current by every write to the section): positions whose block and fluid
					// both do not random-tick are skipped without reading the palette, exactly the case where vanilla
					// reads the state and does nothing with it
					long[] bits = useMask ? ((RandomTickMask.Section) section).zenith$tickBits() : null;
					for (int i = 0; i < tickSpeed; i++) {
						// Level.getBlockRandomPos inlined: same LCG step, but the BlockPos is only built for a position
						// that will actually be ticked (it was 370 MB of garbage per 4,000 frames of flight)
						self.randValue = self.randValue * 3 + 1013904223;
						int val = self.randValue >> 2;
						profiler.push("randomTick");
						int lx = val & 15, ly = val >> 16 & 15, lz = val >> 8 & 15;
						if (bits != null) {
							int bit = ly << 8 | lz << 4 | lx;
							boolean set = (bits[bit >> 6] & 1L << bit) != 0L;
							if (dev.zenith.util.Verify.ENABLED) {
								BlockState actual = section.getBlockState(lx, ly, lz);
								dev.zenith.util.Verify.check("world.random_tick_bits", set == (actual.isRandomlyTicking() || actual.getFluidState().isRandomlyTicking()), () -> actual + " at " + (minX + lx) + "," + (minYInSection + ly) + "," + (minZ + lz));
							}
							if (!set) {
								profiler.pop();
								continue;
							}
						}
						BlockState blockState = section.getBlockState(lx, ly, lz);
						BlockPos pos = new BlockPos(minX + lx, minYInSection + ly, minZ + lz);
						if (blockState.isRandomlyTicking()) {
							blockState.randomTick(self, pos, random);
						}

						FluidState fluidState = blockState.getFluidState();
						if (fluidState.isRandomlyTicking()) {
							fluidState.randomTick(self, pos, random);
						}

						profiler.pop();
					}
				}
			}
		}

		profiler.pop();
	}
}
