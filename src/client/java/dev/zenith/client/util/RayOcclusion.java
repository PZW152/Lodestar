package dev.zenith.client.util;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/**
 * Block-grid ray casting from the camera to an entity's box, the technique of the Entity Culling mod: an entity is
 * hidden when every ray from the eye to its centre and its 8 corners passes through a full opaque block.
 * Runs on the render thread on cached chunk sections; only ever asked about entities already inside the frustum.
 */
public final class RayOcclusion {
	private static final double MAX_DIST_SQR = 128.0 * 128.0;
	private static Level cachedLevel;
	private static int cachedCx = Integer.MIN_VALUE, cachedCz = Integer.MIN_VALUE;
	private static LevelChunk cachedChunk;

	private RayOcclusion() {
	}

	/** Only called from the thread that runs the raycasts. */
	public static void resetCache() {
		cachedLevel = null;
		cachedChunk = null;
		cachedCx = cachedCz = Integer.MIN_VALUE;
	}

	/** @return true when no ray reaches the box */
	public static boolean occluded(Level level, double cx, double cy, double cz, AABB box) {
		double mx = (box.minX + box.maxX) * 0.5, my = (box.minY + box.maxY) * 0.5, mz = (box.minZ + box.maxZ) * 0.5;
		double ddx = mx - cx, ddy = my - cy, ddz = mz - cz;
		if (ddx * ddx + ddy * ddy + ddz * ddz > MAX_DIST_SQR) return false;
		if (level != cachedLevel) {
			cachedLevel = level;
			cachedChunk = null;
			cachedCx = cachedCz = Integer.MIN_VALUE;
		}
		if (opaque(level, Mth.floor(cx), Mth.floor(cy), Mth.floor(cz))) return false; // camera inside a block (spectator): don't guess
		if (clear(level, cx, cy, cz, mx, my, mz)) return false;
		for (int i = 0; i < 8; i++) {
			double px = (i & 1) == 0 ? box.minX : box.maxX;
			double py = (i & 2) == 0 ? box.minY : box.maxY;
			double pz = (i & 4) == 0 ? box.minZ : box.maxZ;
			if (clear(level, cx, cy, cz, px, py, pz)) return false;
		}
		return true;
	}

	private static boolean clear(Level level, double x0, double y0, double z0, double x1, double y1, double z1) {
		int ix = Mth.floor(x0), iy = Mth.floor(y0), iz = Mth.floor(z0);
		int ex = Mth.floor(x1), ey = Mth.floor(y1), ez = Mth.floor(z1);
		double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
		double tdx = dx == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dx);
		double tdy = dy == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dy);
		double tdz = dz == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dz);
		double tx = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? ix + 1 - x0 : x0 - ix) * tdx;
		double ty = dy == 0 ? Double.MAX_VALUE : (dy > 0 ? iy + 1 - y0 : y0 - iy) * tdy;
		double tz = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? iz + 1 - z0 : z0 - iz) * tdz;
		int steps = Math.abs(ex - ix) + Math.abs(ey - iy) + Math.abs(ez - iz);
		for (int n = 0; n < steps; n++) {
			if (tx < ty) {
				if (tx < tz) {
					ix += sx;
					tx += tdx;
				} else {
					iz += sz;
					tz += tdz;
				}
			} else if (ty < tz) {
				iy += sy;
				ty += tdy;
			} else {
				iz += sz;
				tz += tdz;
			}
			if (ix == ex && iy == ey && iz == ez) return true;
			if (opaque(level, ix, iy, iz)) return false;
		}
		return true;
	}

	private static boolean opaque(Level level, int x, int y, int z) {
		int cx = x >> 4, cz = z >> 4;
		LevelChunk chunk = cachedChunk;
		if (cx != cachedCx || cz != cachedCz || chunk == null) {
			chunk = level.getChunk(cx, cz);
			cachedChunk = chunk;
			cachedCx = cx;
			cachedCz = cz;
		}
		int index = chunk.getSectionIndex(y);
		if (index < 0 || index >= chunk.getSectionsCount()) return false;
		LevelChunkSection section = chunk.getSection(index);
		return !section.hasOnlyAir() && section.getBlockState(x & 15, y & 15, z & 15).isSolidRender();
	}
}
