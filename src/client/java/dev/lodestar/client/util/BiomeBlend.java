package dev.lodestar.client.util;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;

/**
 * Vanilla blends a biome colour (grass, foliage, water) by sampling the (2r+1)^2 columns around each block one by one:
 * 225 biome lookups per tinted block at the maximum blend. Here a whole 16x16 layer of a chunk is done at once: the
 * (16+2r)^2 column colours are looked up once and every block's window total comes from a summed-area table. The
 * totals are the same integer sums vanilla adds up, divided the same way, so every colour is identical.
 */
public final class BiomeBlend {
	private static final ThreadLocal<int[][]> SCRATCH = ThreadLocal.withInitial(() -> new int[3][0]);

	private BiomeBlend() {
	}

	public static void fillLayer(Level level, ColorResolver resolver, int chunkX, int y, int chunkZ, int dist, int[] layer) {
		int side = 16 + 2 * dist;
		int stride = side + 1;
		int[][] scratch = SCRATCH.get();
		if (scratch[0].length < stride * stride) {
			for (int c = 0; c < 3; c++) scratch[c] = new int[stride * stride];
		}
		int[] sr = scratch[0], sg = scratch[1], sb = scratch[2];
		int x0 = chunkX * 16 - dist, z0 = chunkZ * 16 - dist;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// summed-area tables, row/column 0 are zero
		for (int i = 0; i < stride; i++) {
			sr[i] = sg[i] = sb[i] = 0;
			sr[i * stride] = sg[i * stride] = sb[i * stride] = 0;
		}
		for (int gz = 0; gz < side; gz++) {
			int rowR = 0, rowG = 0, rowB = 0;
			for (int gx = 0; gx < side; gx++) {
				int x = x0 + gx, z = z0 + gz;
				pos.set(x, y, z);
				int color = resolver.getColor(level.getBiome(pos).value(), x, z);
				rowR += ARGB.red(color);
				rowG += ARGB.green(color);
				rowB += ARGB.blue(color);
				int at = (gz + 1) * stride + gx + 1, above = gz * stride + gx + 1;
				sr[at] = sr[above] + rowR;
				sg[at] = sg[above] + rowG;
				sb[at] = sb[above] + rowB;
			}
		}
		int count = (dist * 2 + 1) * (dist * 2 + 1);
		int w = 2 * dist + 1;
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				// window covers grid columns lx..lx+2d, rows lz..lz+2d
				int a = lz * stride + lx, b = lz * stride + lx + w, c = (lz + w) * stride + lx, d = (lz + w) * stride + lx + w;
				int r = sr[d] - sr[b] - sr[c] + sr[a];
				int g = sg[d] - sg[b] - sg[c] + sg[a];
				int bl = sb[d] - sb[b] - sb[c] + sb[a];
				layer[lz << 4 | lx] = ARGB.color(r / count, g / count, bl / count);
			}
		}
	}
}
