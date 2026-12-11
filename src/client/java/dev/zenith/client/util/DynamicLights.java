package dev.zenith.client.util;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Dynamic lights: light-emitting things that move (a torch in hand, a dropped glowstone block, a burning zombie,
 * a blaze, a fireball) light their surroundings like the block they stand for would.
 * <p>
 * The light is added where vanilla computes light for rendering (LightCoordsUtil.getLightCoords, used by chunk
 * meshes, entities, block entities, particles and fluids), so it looks exactly like block light: same lightmap,
 * same smooth lighting, same flicker. The world's real light data is never touched, so mob spawning, plant growth
 * and the server are unaffected. Light falls off by one level per block of straight-line distance; like other
 * dynamic-light implementations it is not blocked by walls.
 * <p>
 * Sources are collected once per client tick into an immutable snapshot that chunk-meshing threads read without
 * locks. Chunk sections are rebuilt (in the background, like any block change) only around a source that moved to
 * another block, changed brightness, appeared or disappeared.
 */
public final class DynamicLights {
	private static final int MAX_SOURCES = 256;
	private static final double MAX_DISTANCE_SQR = 128.0 * 128.0;

	/** Immutable set of light sources; arrays are never modified after publication. */
	private record Snapshot(int n, double[] x, double[] y, double[] z, float[] level, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
	}

	private static final Snapshot EMPTY = new Snapshot(0, new double[0], new double[0], new double[0], new float[0], 0, 0, 0, -1, -1, -1);
	private static volatile Snapshot current = EMPTY;

	/** Last published block position and level of each source, to know which sections to rebuild. */
	private static final class Tracked {
		int bx, by, bz;
		float level;
		boolean seen;
	}

	private static final Int2ObjectOpenHashMap<Tracked> TRACKED = new Int2ObjectOpenHashMap<>();
	private static ClientLevel trackedLevel;

	private DynamicLights() {
	}

	/** @return the light an item gives off when held, dropped or framed (0 = none) */
	public static int itemLight(ItemStack stack, boolean underwater) {
		if (stack.isEmpty()) return 0;
		Item item = stack.getItem();
		if (underwater && (item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.COPPER_TORCH || item == Items.CAMPFIRE
			|| item == Items.SOUL_CAMPFIRE || item == Items.LAVA_BUCKET || item == Items.FIRE_CHARGE)) {
			return 0;
		}
		if (item instanceof BlockItem blockItem) return blockItem.getBlock().defaultBlockState().getLightEmission();
		if (item == Items.LAVA_BUCKET) return 15;
		if (item == Items.NETHER_STAR) return 14;
		if (item == Items.FIRE_CHARGE || item == Items.BLAZE_ROD) return 10;
		if (item == Items.GLOWSTONE_DUST || item == Items.GLOW_INK_SAC || item == Items.GLOW_BERRIES || item == Items.SPECTRAL_ARROW
			|| item == Items.BLAZE_POWDER || item == Items.MAGMA_CREAM) {
			return 8;
		}
		return 0;
	}

	/** @return the light an entity gives off right now (0 = none) */
	public static float entityLight(Entity entity) {
		if (entity.isSpectator() || entity.isInvisible() && !(entity instanceof ItemFrame)) return 0;
		float light = 0;
		if (entity.isOnFire() && !entity.fireImmune()) light = 15;
		boolean underwater = entity.isUnderWater();
		if (entity instanceof LivingEntity living) {
			light = Math.max(light, Math.max(itemLight(living.getMainHandItem(), underwater), itemLight(living.getOffhandItem(), underwater)));
			if (entity instanceof Blaze) light = Math.max(light, 10);
			else if (entity instanceof MagmaCube) light = Math.max(light, 8);
			else if (entity instanceof GlowSquid squid && squid.getDarkTicksRemaining() == 0) light = Math.max(light, 8);
			else if (entity instanceof Creeper creeper) light = Math.max(light, creeper.getSwelling(1.0F) * 10.0F);
		} else if (entity instanceof ItemEntity item) {
			light = Math.max(light, itemLight(item.getItem(), underwater));
		} else if (entity instanceof ItemFrame frame) {
			light = Math.max(light, itemLight(frame.getItem(), false));
		} else if (entity instanceof Fireball || entity instanceof DragonFireball) {
			light = Math.max(light, 14);
		} else if (entity instanceof PrimedTnt) {
			light = Math.max(light, 10);
		} else if (entity instanceof SpectralArrow) {
			light = Math.max(light, 8);
		} else if (entity instanceof FireworkRocketEntity) {
			light = Math.max(light, 12);
		} else if (entity instanceof ExperienceOrb) {
			light = Math.max(light, 6);
		}
		return light;
	}

	/** Called at the end of each client level tick: collect sources, publish them, rebuild affected sections. */
	public static void tick(ClientLevel level) {
		Minecraft mc = Minecraft.getInstance();
		if (level != trackedLevel) {
			TRACKED.clear();
			trackedLevel = level;
		}
		Vec3 camera = mc.gameRenderer.mainCamera().position();
		double[] xs = new double[16], ys = new double[16], zs = new double[16];
		float[] ls = new float[16];
		int n = 0;
		double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
		double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
		for (Tracked t : TRACKED.values()) t.seen = false;
		for (Entity entity : level.entitiesForRendering()) {
			if (n >= MAX_SOURCES) break;
			if (entity.distanceToSqr(camera) > MAX_DISTANCE_SQR) continue;
			float light = entityLight(entity);
			if (light < 1) continue;
			double x = entity.getX(), y = entity.getY() + entity.getBbHeight() * 0.6, z = entity.getZ();
			if (n == xs.length) {
				xs = java.util.Arrays.copyOf(xs, n * 2);
				ys = java.util.Arrays.copyOf(ys, n * 2);
				zs = java.util.Arrays.copyOf(zs, n * 2);
				ls = java.util.Arrays.copyOf(ls, n * 2);
			}
			xs[n] = x;
			ys[n] = y;
			zs[n] = z;
			ls[n] = light;
			n++;
			minX = Math.min(minX, x - light);
			minY = Math.min(minY, y - light);
			minZ = Math.min(minZ, z - light);
			maxX = Math.max(maxX, x + light);
			maxY = Math.max(maxY, y + light);
			maxZ = Math.max(maxZ, z + light);

			int bx = net.minecraft.util.Mth.floor(x), by = net.minecraft.util.Mth.floor(y), bz = net.minecraft.util.Mth.floor(z);
			Tracked t = TRACKED.get(entity.getId());
			if (t == null) {
				t = new Tracked();
				TRACKED.put(entity.getId(), t);
				t.bx = bx;
				t.by = by;
				t.bz = bz;
				t.level = light;
				dirty(bx, by, bz, light);
			} else if (t.bx != bx || t.by != by || t.bz != bz || Math.abs(t.level - light) >= 1) {
				dirty(t.bx, t.by, t.bz, t.level);
				dirty(bx, by, bz, light);
				t.bx = bx;
				t.by = by;
				t.bz = bz;
				t.level = light;
			}
			t.seen = true;
		}
		for (ObjectIterator<Tracked> it = TRACKED.values().iterator(); it.hasNext(); ) {
			Tracked t = it.next();
			if (!t.seen) {
				dirty(t.bx, t.by, t.bz, t.level);
				it.remove();
			}
		}
		current = n == 0 ? EMPTY : new Snapshot(n, xs, ys, zs, ls, minX, minY, minZ, maxX, maxY, maxZ);
	}

	public static String debug(int bx, int by, int bz) {
		return "sources=" + current.n + " tracked=" + TRACKED.size() + " light16@player=" + blockLight16(bx, by, bz);
	}

	/** The world was left: drop every source. */
	public static void clear() {
		TRACKED.clear();
		trackedLevel = null;
		current = EMPTY;
	}

	private static void dirty(int bx, int by, int bz, float light) {
		int r = (int) Math.ceil(light);
		var extractor = Minecraft.getInstance().levelExtractor;
		int x0 = SectionPos.blockToSectionCoord(bx - r), x1 = SectionPos.blockToSectionCoord(bx + r);
		int y0 = SectionPos.blockToSectionCoord(by - r), y1 = SectionPos.blockToSectionCoord(by + r);
		int z0 = SectionPos.blockToSectionCoord(bz - r), z1 = SectionPos.blockToSectionCoord(bz + r);
		for (int sx = x0; sx <= x1; sx++) {
			for (int sy = y0; sy <= y1; sy++) {
				for (int sz = z0; sz <= z1; sz++) {
					extractor.setSectionDirty(sx, sy, sz);
				}
			}
		}
	}

	/**
	 * @return dynamic block light at the block, in smooth-light units (0..240, 16 per level); any thread
	 */
	public static int blockLight16(int bx, int by, int bz) {
		Snapshot s = current;
		if (s.n == 0) return 0;
		double cx = bx + 0.5, cy = by + 0.5, cz = bz + 0.5;
		if (cx < s.minX || cx > s.maxX || cy < s.minY || cy > s.maxY || cz < s.minZ || cz > s.maxZ) return 0;
		double best = 0;
		for (int i = 0; i < s.n; i++) {
			double l = s.level[i];
			if (l <= best) continue;
			double dx = s.x[i] - cx, dy = s.y[i] - cy, dz = s.z[i] - cz;
			double d2 = dx * dx + dy * dy + dz * dz;
			double reach = l - best;
			if (d2 >= reach * reach) continue;
			double v = l - Math.sqrt(d2);
			if (v > best) best = v;
		}
		return (int) (Math.min(best, 15.0) * 16.0 + 0.5);
	}

	/** Raise the block-light part of packed light coordinates to the dynamic light at the block. */
	public static int apply(int coords, int bx, int by, int bz) {
		if (coords == 15728880) return coords;
		int dynamic = blockLight16(bx, by, bz);
		return dynamic > (coords & 0xFF) ? (coords & ~0xFF) | dynamic : coords;
	}
}
