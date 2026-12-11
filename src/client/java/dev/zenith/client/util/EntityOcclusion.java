package dev.zenith.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.AABB;

/**
 * Entity occlusion culling on top of vanilla's frustum check, using the section occlusion graph that vanilla
 * already builds for terrain (the same idea as Sodium's entity culling, with no extra raycasting).
 * An entity is skipped only when every section its box touches is compiled, non-empty and was not reached by the
 * graph this frame: those are exactly the sections whose terrain is not drawn because walls hide them.
 */
public final class EntityOcclusion {
	public static int generation = 1;
	public static long culled;
	private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

	private EntityOcclusion() {
	}

	public static long rayCulled;
	/** culled entities closer than 7 blocks: in the sealed-room benchmark all of those are in plain view */
	public static long rayCulledNear;
	private static int cameraEpoch;
	private static double epochX = Double.NaN, epochY, epochZ;

	public static boolean isOccluded(Minecraft mc, ViewArea viewArea, Entity entity, double camX, double camY, double camZ) {
		if (viewArea == null || exempt(mc, entity)) return false;
		AABB box = entity.getBoundingBox();
		if (box.getSize() < 0.01 || box.hasNaN()) return false;
		if (graphOccluded(viewArea, box.inflate(1.0))) {
			culled++;
			return true;
		}
		// the section graph is coarse (a room's air leaks through any section face it touches): cast rays, cached
		double ddx = camX - epochX, ddy = camY - epochY, ddz = camZ - epochZ;
		if (!(ddx * ddx + ddy * ddy + ddz * ddz < 0.25)) {
			cameraEpoch++;
			epochX = camX;
			epochY = camY;
			epochZ = camZ;
			OcclusionWorker.camera(camX, camY, camZ, cameraEpoch);
		}
		EntityVisCache cache = (EntityVisCache) entity;
		long now = System.nanoTime();
		long checkedAt = cache.zenith$visCheckedAt();
		// 30-49 ms, spread by entity id: results computed together must not all expire together again
		long ttl = 30_000_000L + (long) ((entity.getId() * 0x9E3779B1) >>> 27) * 600_000L;
		if (cache.zenith$visEpoch() != cameraEpoch || now - checkedAt >= ttl) OcclusionWorker.request(entity, cache);
		if (checkedAt == Long.MIN_VALUE) return false; // no result yet: render it
		boolean occluded = cache.zenith$visOccluded();
		if (occluded) {
			rayCulled++;
			double nx = entity.getX() - camX, ny = entity.getY() - camY, nz = entity.getZ() - camZ;
			if (nx * nx + ny * ny + nz * nz < 49.0) rayCulledNear++;
		}
		return occluded;
	}

	private static boolean graphOccluded(ViewArea viewArea, AABB box) {
		int x0 = (int) Math.floor(box.minX) >> 4, x1 = (int) Math.floor(box.maxX) >> 4;
		int y0 = (int) Math.floor(box.minY) >> 4, y1 = (int) Math.floor(box.maxY) >> 4;
		int z0 = (int) Math.floor(box.minZ) >> 4, z1 = (int) Math.floor(box.maxZ) >> 4;
		if ((x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 27) return false;
		int gen = generation;
		for (int sx = x0; sx <= x1; sx++) {
			for (int sy = y0; sy <= y1; sy++) {
				for (int sz = z0; sz <= z1; sz++) {
					SectionRenderDispatcher.RenderSection section = viewArea.getRenderSectionAt(POS.set(sx << 4, sy << 4, sz << 4));
					if (section == null) return false;
					SectionMesh mesh = section.sectionMesh.get();
					if (mesh == CompiledSectionMesh.EMPTY || mesh == CompiledSectionMesh.UNCOMPILED) return false;
					if (((SectionStamp) section).zenith$stamp() == gen) return false;
				}
			}
		}
		return true;
	}

	private static boolean exempt(Minecraft mc, Entity entity) {
		// name tags, glow outlines, leads and beams are drawn through or across walls
		return entity instanceof Player
			|| entity.hasCustomName()
			|| mc.shouldEntityAppearGlowing(entity)
			|| entity.isVehicle()
			|| entity.isPassenger()
			|| entity instanceof Leashable leashable && leashable.getLeashHolder() != null
			|| entity instanceof Display
			|| entity instanceof EnderDragon
			|| entity instanceof EndCrystal
			|| entity instanceof Guardian
			|| entity instanceof FishingHook
			|| entity instanceof LightningBolt;
	}
}
