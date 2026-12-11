package dev.zenith.bench;

import dev.zenith.Zenith;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * "tnt" scenario: a solid cube of TNT (side -Pzenith.bench.tnt, default 20 = 8,000 blocks) on the surface at the
 * origin, lit in the middle. Times every server tick from ignition until no primed TNT is left, and reports how many
 * ticks the chain took, the total and worst tick time, and what was left (items, TNT never reached).
 */
final class TntBenchmark {
	private static final int SIDE = Integer.getInteger("zenith.bench.tnt", 20);
	private static final int MAX_TICKS = 6000;
	private static int ticks = -1;
	private static int quiet;
	private static final long[] samples = new long[MAX_TICKS];
	private static int peakTnt;
	private static BlockPos base;

	private TntBenchmark() {
	}

	/** @return true when done */
	static boolean tick(MinecraftServer server, long dt) {
		ServerLevel level = server.overworld();
		if (ticks < 0) {
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
			base = new BlockPos(-SIDE / 2, y, -SIDE / 2);
			for (BlockPos p : BlockPos.betweenClosed(base, base.offset(SIDE - 1, SIDE - 1, SIDE - 1))) {
				level.setBlock(p, Blocks.TNT.defaultBlockState(), 2 | 16);
			}
			BlockPos mid = base.offset(SIDE / 2, SIDE / 2, SIDE / 2);
			level.setBlock(mid, Blocks.AIR.defaultBlockState(), 3);
			PrimedTnt tnt = new PrimedTnt(level, mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, null);
			tnt.setFuse(1);
			level.addFreshEntity(tnt);
			ticks = 0;
			return false;
		}
		if (ticks > 0) samples[ticks - 1] = dt;
		AABB box = new AABB(base).inflate(SIDE + 64);
		// primed TNT thrown into chunks outside the loaded square never ticks, so it does not count
		int primed = level.getEntitiesOfClass(PrimedTnt.class, box, e -> level.isPositionEntityTicking(e.blockPosition())).size();
		peakTnt = Math.max(peakTnt, primed);
		quiet = primed == 0 ? quiet + 1 : 0;
		ticks++;
		if (quiet >= 40 || ticks >= MAX_TICKS) {
			int n = ticks - 1;
			long[] s = Arrays.copyOf(samples, n);
			long total = 0, max = 0;
			int over50 = 0;
			for (long v : s) {
				total += v;
				max = Math.max(max, v);
				if (v > 50_000_000L) over50++;
			}
			int left = 0;
			for (BlockPos p : BlockPos.betweenClosed(base, base.offset(SIDE - 1, SIDE - 1, SIDE - 1))) {
				if (level.getBlockState(p).is(Blocks.TNT)) left++;
			}
			int items = level.getEntitiesOfClass(ItemEntity.class, box).size();
			Zenith.LOGGER.info("[BENCH] tnt {}^3={}: chain {} ticks, server busy {} ms total, worst tick {} ms, ticks over 50 ms {}, peak primed {}, tnt left {}, item entities {}",
				SIDE, SIDE * SIDE * SIDE, n, total / 1_000_000, String.format("%.1f", max / 1e6), over50, peakTnt, left, items);
			dev.zenith.util.Verify.report();
			server.halt(false);
			return true;
		}
		return false;
	}
}
