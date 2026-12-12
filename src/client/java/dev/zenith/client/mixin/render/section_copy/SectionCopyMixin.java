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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mesh building reads every block of a section and its neighbours many times (face culling, ambient occlusion, fluid
 * heights): each read unpacked the palette index from the bit storage and looked it up in the palette. The copied
 * section is immutable, so each position is decoded at most once and remembered in a flat array; neighbour copies,
 * which are only read along the shared border, decode only those blocks. The copy is shared by the compile tasks of
 * up to 27 sections on several threads: a slot is either empty or holds the (immutable, long-published) block state
 * for that position, so a racing thread at worst decodes the same state again.
 */
@Mixin(SectionCopy.class)
public abstract class SectionCopyMixin {
	@Shadow @Final private @Nullable PalettedContainer<BlockState> section;
	@Shadow @Final private LevelHeightAccessor levelHeightAccessor;

	@Unique private BlockState[] zenith$flat;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void zenith$allocate(CallbackInfo ci) {
		if (this.section != null) this.zenith$flat = new BlockState[4096];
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
			int i = (y & 15) << 8 | (z & 15) << 4 | (x & 15);
			BlockState state = flat[i];
			if (state == null) {
				state = states.get(x & 15, y & 15, z & 15);
				flat[i] = state;
			}
			return state;
		} catch (Throwable t) {
			CrashReport report = CrashReport.forThrowable(t, "Getting block state");
			CrashReportCategory category = report.addCategory("Block being got");
			category.setDetail("Location", () -> CrashReportUtil.formatLocation(this.levelHeightAccessor, x, y, z));
			throw new ReportedException(report);
		}
	}
}
