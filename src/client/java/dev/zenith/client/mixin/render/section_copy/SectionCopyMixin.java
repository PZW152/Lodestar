package dev.zenith.client.mixin.render.section_copy;

import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.CrashReportUtil;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Mesh building reads every block of a section and its neighbours many times (face culling, ambient occlusion, fluid
 * heights): each read unpacked the palette index from the bit storage and looked it up in the palette. The copied
 * section is immutable, so it is unpacked once into a flat array on first read and every later read is an array load.
 * The copy is shared by the compile tasks of up to 27 sections on several threads: the array is filled completely
 * before it is published through a volatile field, and a thread that races the first one just fills its own.
 */
@Mixin(SectionCopy.class)
public abstract class SectionCopyMixin {
	@Shadow @Final private @Nullable PalettedContainer<BlockState> section;
	@Shadow @Final private LevelHeightAccessor levelHeightAccessor;

	@Unique private volatile BlockState[] zenith$flat;

	@Unique
	private BlockState[] zenith$unpack(PalettedContainer<BlockState> states) {
		BlockState[] flat = new BlockState[4096];
		for (int y = 0; y < 16; y++) {
			for (int z = 0; z < 16; z++) {
				for (int x = 0; x < 16; x++) {
					flat[y << 8 | z << 4 | x] = states.get(x, y, z);
				}
			}
		}
		this.zenith$flat = flat;
		return flat;
	}

	/**
	 * @author Zenith
	 * @reason read from a flat array unpacked once, see class comment
	 */
	@Overwrite
	public BlockState getBlockState(final BlockPos pos) {
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		PalettedContainer<BlockState> states = this.section;
		if (states == null) {
			return Blocks.AIR.defaultBlockState();
		}

		try {
			BlockState[] flat = this.zenith$flat;
			if (flat == null) flat = this.zenith$unpack(states);
			return flat[(y & 15) << 8 | (z & 15) << 4 | (x & 15)];
		} catch (Throwable t) {
			CrashReport report = CrashReport.forThrowable(t, "Getting block state");
			CrashReportCategory category = report.addCategory("Block being got");
			category.setDetail("Location", () -> CrashReportUtil.formatLocation(this.levelHeightAccessor, x, y, z));
			throw new ReportedException(report);
		}
	}
}
