package dev.zenith.mixin.world.explosions;

import dev.zenith.util.BlockChangeCounter;
import dev.zenith.util.ChunkRegion;
import dev.zenith.util.ZenithPool;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Explosions, the core of TNT lag. Same results as vanilla, bit for bit:
 * <ul>
 * <li>Block rays: the 1,352 rays draw their random strength in vanilla's order first (that is the only randomness),
 * then run on all cores over a snapshot of the loaded chunks, and the hit positions go into the set in vanilla's ray
 * order, so the set, its iteration order and the later shuffle are unchanged. A ray that stays in one block for
 * several steps looks the block up once.</li>
 * <li>Entity exposure (27 line-of-sight traces per TNT, for every entity in range): computed for all entities in
 * parallel up front, then used in vanilla's loop only if the entity has not moved and no block in the level changed
 * since; otherwise vanilla recomputes it right there.</li>
 * </ul>
 * Explosions whose damage calculator or source entity changes block resistance (wither skulls, TNT minecarts, TNT
 * that went through a portal, wind charges...), reach an unloaded chunk, or are very large keep the single-thread
 * path (still with the per-ray block cache).
 */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
	@Unique private static final double[] DX = new double[1352], DY = new double[1352], DZ = new double[1352];

	static {
		int i = 0;
		for (int xx = 0; xx < 16; xx++) {
			for (int yy = 0; yy < 16; yy++) {
				for (int zz = 0; zz < 16; zz++) {
					if (xx == 0 || xx == 15 || yy == 0 || yy == 15 || zz == 0 || zz == 15) {
						double xd = xx / 15.0F * 2.0F - 1.0F;
						double yd = yy / 15.0F * 2.0F - 1.0F;
						double zd = zz / 15.0F * 2.0F - 1.0F;
						double d = Math.sqrt(xd * xd + yd * yd + zd * zd);
						DX[i] = xd / d;
						DY[i] = yd / d;
						DZ[i] = zd / d;
						i++;
					}
				}
			}
		}
	}

	/** Entity classes that keep Entity's block-resistance and should-block-explode hooks. */
	@Unique
	private static final ClassValue<Boolean> PLAIN_SOURCE = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> c) {
			try {
				return c.getMethod("getBlockExplosionResistance", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, FluidState.class, float.class)
					.getDeclaringClass() == Entity.class
					&& c.getMethod("shouldBlockExplode", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, float.class).getDeclaringClass() == Entity.class;
			} catch (NoSuchMethodException e) {
				return false;
			}
		}
	};

	@Unique private static long[][] ZENITH$HITS;
	@Unique private static boolean ZENITH$BUSY;

	@Shadow @Final private ServerLevel level;
	@Shadow @Final private Vec3 center;
	@Shadow @Final private @Nullable Entity source;
	@Shadow @Final private float radius;
	@Shadow @Final private DamageSource damageSource;
	@Shadow @Final private ExplosionDamageCalculator damageCalculator;

	/** True when block resistance is exactly ExplosionDamageCalculator's and every block may explode. */
	@Unique
	private boolean zenith$plainBlocks() {
		Class<?> c = this.damageCalculator.getClass();
		if (c == ExplosionDamageCalculator.class) return true;
		return c == EntityBasedExplosionDamageCalculator.class && this.source != null && PLAIN_SOURCE.get(this.source.getClass());
	}

	/**
	 * One ray, as vanilla walks it, through blocks read from {@code blocks}. Writes the positions vanilla would add
	 * (consecutive repeats dropped: adding them again does not change the set) and returns how many.
	 */
	@Unique
	private int zenith$ray(BlockGetter blocks, boolean plain, int i, float strength, long[] out) {
		ServerExplosion self = (ServerExplosion) (Object) this;
		double xd = DX[i], yd = DY[i], zd = DZ[i];
		float remainingPower = this.radius * (0.7F + strength * 0.6F);
		double xp = this.center.x, yp = this.center.y, zp = this.center.z;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int lx = 0, ly = 0, lz = 0;
		boolean have = false, inBounds = false, hasResistance = false;
		float resistance = 0.0F;
		BlockState block = null;
		long last = Long.MIN_VALUE;
		int n = 0;
		while (remainingPower > 0.0F) {
			int bx = Mth.floor(xp), by = Mth.floor(yp), bz = Mth.floor(zp);
			if (!have || bx != lx || by != ly || bz != lz) {
				pos.set(bx, by, bz);
				block = blocks.getBlockState(pos);
				FluidState fluid = blocks.getFluidState(pos);
				inBounds = this.level.isInWorldBounds(pos);
				if (plain) {
					hasResistance = !(block.isAir() && fluid.isEmpty());
					if (hasResistance) resistance = Math.max(block.getBlock().getExplosionResistance(), fluid.getExplosionResistance());
				} else if (inBounds) {
					Optional<Float> r = this.damageCalculator.getBlockExplosionResistance(self, blocks, pos, block, fluid);
					hasResistance = r.isPresent();
					if (hasResistance) resistance = r.get();
				}
				lx = bx;
				ly = by;
				lz = bz;
				have = true;
			}
			if (!inBounds) break;
			if (hasResistance) remainingPower -= (resistance + 0.3F) * 0.3F;
			if (remainingPower > 0.0F && (plain || this.damageCalculator.shouldBlockExplode(self, blocks, pos.set(bx, by, bz), block, remainingPower))) {
				long packed = BlockPos.asLong(bx, by, bz);
				if (packed != last) {
					out[n++] = packed;
					last = packed;
				}
			}
			xp += xd * 0.3F;
			yp += yd * 0.3F;
			zp += zd * 0.3F;
			remainingPower -= 0.22500001F;
		}
		return n;
	}

	/**
	 * @author Zenith
	 * @reason parallel block rays with identical results, see class comment
	 */
	@Overwrite
	private List<BlockPos> calculateExplodedPositions() {
		float[] strength = new float[1352];
		for (int i = 0; i < 1352; i++) strength[i] = this.level.getRandom().nextFloat();
		// most steps a ray can take: power <= radius * 1.3, each step costs at least 0.225 and moves 0.3
		int maxSteps = (int) Math.ceil(this.radius * 1.3F / 0.22500001F) + 1;
		// one buffer for the hits, reused between explosions
		boolean reuse = !ZENITH$BUSY;
		long[][] buf = reuse ? ZENITH$HITS : null;
		if (buf == null || buf[0].length < maxSteps) {
			buf = new long[1352][maxSteps];
			if (reuse) ZENITH$HITS = buf;
		}
		ObjectArrayList<BlockPos> result;
		ZENITH$BUSY = true;
		try {
			result = this.zenith$positions(strength, buf, maxSteps);
		} finally {
			if (reuse) ZENITH$BUSY = false;
		}
		if (dev.zenith.util.Verify.ENABLED) {
			List<BlockPos> vanilla = this.zenith$vanillaPositions(strength);
			dev.zenith.util.Verify.check("explosion.rays", vanilla.equals(result), () -> "vanilla " + vanilla.size() + " zenith " + result.size());
		}
		return result;
	}

	@Unique
	private ObjectArrayList<BlockPos> zenith$positions(float[] strength, long[][] hits, int maxSteps) {
		int[] counts = new int[1352];
		boolean plain = this.zenith$plainBlocks();
		ChunkRegion region = null;
		if (plain && maxSteps <= 64) {
			double reach = maxSteps * 0.3 + 1.0;
			region = ChunkRegion.of(this.level, this.center.x - reach, this.center.z - reach, this.center.x + reach, this.center.z + reach);
		}
		boolean done = false;
		if (region != null) {
			ChunkRegion r = region;
			try {
				ZenithPool.forEach(1352, 24, ZenithPool.THREADS, i -> counts[i] = this.zenith$ray(r, true, i, strength[i], hits[i]));
				done = true;
			} catch (ChunkRegion.Outside e) {
				// fall through to the server-thread walk
			}
		}
		if (!done) {
			for (int i = 0; i < 1352; i++) counts[i] = this.zenith$ray(this.level, plain, i, strength[i], hits[i]);
		}
		// The set's contents and iteration order depend only on the order of first insertions (re-adding is a no-op),
		// so rays revisiting a position (~20x more hits than positions) are filtered by a primitive set first.
		Set<BlockPos> toBlowSet = new HashSet<>();
		it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(1024);
		for (int i = 0; i < 1352; i++) {
			long[] h = hits[i];
			for (int k = 0, n = counts[i]; k < n; k++) {
				if (seen.add(h[k])) toBlowSet.add(BlockPos.of(h[k]));
			}
		}
		return new ObjectArrayList<>(toBlowSet);
	}

	/** Vanilla's calculateExplodedPositions with the random draws passed in, for -Pverify. */
	@Unique
	private List<BlockPos> zenith$vanillaPositions(float[] strength) {
		ServerExplosion self = (ServerExplosion) (Object) this;
		Set<BlockPos> toBlowSet = new HashSet<>();
		for (int i = 0; i < 1352; i++) {
			double xd = DX[i], yd = DY[i], zd = DZ[i];
			float remainingPower = this.radius * (0.7F + strength[i] * 0.6F);
			double xp = this.center.x, yp = this.center.y, zp = this.center.z;
			while (remainingPower > 0.0F) {
				BlockPos pos = BlockPos.containing(xp, yp, zp);
				BlockState block = this.level.getBlockState(pos);
				FluidState fluid = this.level.getFluidState(pos);
				if (!this.level.isInWorldBounds(pos)) break;
				Optional<Float> resistance = this.damageCalculator.getBlockExplosionResistance(self, this.level, pos, block, fluid);
				if (resistance.isPresent()) remainingPower -= (resistance.get() + 0.3F) * 0.3F;
				if (remainingPower > 0.0F && this.damageCalculator.shouldBlockExplode(self, this.level, pos, block, remainingPower)) toBlowSet.add(pos);
				xp += xd * 0.3F;
				yp += yd * 0.3F;
				zp += zd * 0.3F;
				remainingPower -= 0.22500001F;
			}
		}
		return new ObjectArrayList<>(toBlowSet);
	}

	/** ServerExplosion.getSeenPercent, tracing through {@code blocks}. */
	@Unique
	private static float zenith$seen(BlockGetter blocks, Vec3 center, Entity entity, AABB bb) {
		double xs = 1.0 / ((bb.maxX - bb.minX) * 2.0 + 1.0);
		double ys = 1.0 / ((bb.maxY - bb.minY) * 2.0 + 1.0);
		double zs = 1.0 / ((bb.maxZ - bb.minZ) * 2.0 + 1.0);
		double xOffset = (1.0 - Math.floor(1.0 / xs) * xs) / 2.0;
		double zOffset = (1.0 - Math.floor(1.0 / zs) * zs) / 2.0;
		if (!(xs < 0.0) && !(ys < 0.0) && !(zs < 0.0)) {
			int hits = 0;
			int count = 0;
			for (double xx = 0.0; xx <= 1.0; xx += xs) {
				for (double yy = 0.0; yy <= 1.0; yy += ys) {
					for (double zz = 0.0; zz <= 1.0; zz += zs) {
						double x = Mth.lerp(xx, bb.minX, bb.maxX);
						double y = Mth.lerp(yy, bb.minY, bb.maxY);
						double z = Mth.lerp(zz, bb.minZ, bb.maxZ);
						Vec3 from = new Vec3(x + xOffset, y, z + zOffset);
						if (blocks.clip(new ClipContext(from, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)).getType() == HitResult.Type.MISS) {
							hits++;
						}
						count++;
					}
				}
			}
			return (float) hits / count;
		}
		return 0.0F;
	}

	/**
	 * @author Zenith
	 * @reason exposure computed in parallel up front, see class comment
	 */
	@Overwrite
	private void hurtEntities() {
		if (!(this.radius < 1.0E-5F)) {
			ServerExplosion self = (ServerExplosion) (Object) this;
			float doubleRadius = this.radius * 2.0F;
			int x0 = Mth.floor(this.center.x - doubleRadius - 1.0);
			int x1 = Mth.floor(this.center.x + doubleRadius + 1.0);
			int y0 = Mth.floor(this.center.y - doubleRadius - 1.0);
			int y1 = Mth.floor(this.center.y + doubleRadius + 1.0);
			int z0 = Mth.floor(this.center.z - doubleRadius - 1.0);
			int z1 = Mth.floor(this.center.z + doubleRadius + 1.0);
			List<Entity> entities = this.level.getEntities(this.source, new AABB(x0, y0, z0, x1, y1, z1));

			// exposure for every entity in range, in parallel, over a snapshot of the chunks
			int n = entities.size();
			float[] pre = null;
			AABB[] preBox = null;
			long changesAtStart = ((BlockChangeCounter) this.level).zenith$blockChanges();
			if (n >= 2) {
				double minX = this.center.x, minZ = this.center.z, maxX = minX, maxZ = minZ;
				preBox = new AABB[n];
				for (int i = 0; i < n; i++) {
					Entity e = entities.get(i);
					AABB bb = e.getBoundingBox();
					preBox[i] = bb;
					minX = Math.min(minX, bb.minX);
					minZ = Math.min(minZ, bb.minZ);
					maxX = Math.max(maxX, bb.maxX);
					maxZ = Math.max(maxZ, bb.maxZ);
				}
				ChunkRegion region = ChunkRegion.of(this.level, minX - 1.0, minZ - 1.0, maxX + 1.0, maxZ + 1.0);
				if (region != null) {
					float[] out = new float[n];
					AABB[] boxes = preBox;
					Vec3 c = this.center;
					ZenithPool.forEach(n, 2, ZenithPool.THREADS, i -> {
						Entity e = entities.get(i);
						float v = Float.NaN;
						if (e.level() == this.level && Math.sqrt(e.distanceToSqr(c)) / doubleRadius <= 1.0) {
							try {
								v = zenith$seen(region, c, e, boxes[i]);
							} catch (ChunkRegion.Outside ignored) {
								// recomputed on the server thread below
							}
						}
						out[i] = v;
					});
					pre = out;
				}
			}

			for (int i = 0; i < n; i++) {
				Entity entity = entities.get(i);
				if (!entity.ignoreExplosion(self)) {
					double dist = Math.sqrt(entity.distanceToSqr(this.center)) / doubleRadius;
					if (!(dist > 1.0)) {
						Vec3 entityOrigin = entity instanceof PrimedTnt ? entity.position() : entity.getEyePosition();
						Vec3 direction = entityOrigin.subtract(this.center).normalize();
						boolean shouldDamageEntity = this.damageCalculator.shouldDamageEntity(self, entity);
						float knockbackMultiplier = this.damageCalculator.getKnockbackMultiplier(entity);
						float exposure;
						if (!shouldDamageEntity && knockbackMultiplier == 0.0F) {
							exposure = 0.0F;
						} else if (pre != null && !Float.isNaN(pre[i]) && entity.getBoundingBox() == preBox[i]
							&& ((BlockChangeCounter) this.level).zenith$blockChanges() == changesAtStart) {
							exposure = pre[i];
							if (dev.zenith.util.Verify.ENABLED) {
								float v = ServerExplosion.getSeenPercent(this.center, entity);
								float z = exposure;
								dev.zenith.util.Verify.check("explosion.exposure", Float.floatToIntBits(v) == Float.floatToIntBits(z), () -> "vanilla " + v + " zenith " + z);
							}
						} else {
							exposure = ServerExplosion.getSeenPercent(this.center, entity);
						}
						if (shouldDamageEntity && (this.source == null || this.source.doTeamsAllowDamage(entity))) {
							entity.hurtServer(this.level, this.damageSource, this.damageCalculator.getEntityDamageAmount(self, entity, exposure));
						}

						if (entity.isPushedByExplosions()) {
							double knockbackResistance = entity instanceof LivingEntity livingEntity
								? livingEntity.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)
								: 0.0;
							double knockbackPower = (1.0 - dist) * exposure * knockbackMultiplier * (1.0 - knockbackResistance);
							Vec3 knockback = direction.scale(knockbackPower);
							if (entity.getControllingPassengerOrSelf() instanceof ServerPlayer serverPlayer) {
								serverPlayer.connection.send(new ClientboundAddEntityMotionPacket(entity.getId(), knockback));
								if (entity.canSimulateMovement()) {
									entity.pushFromExplosion(knockback);
								}
							} else {
								entity.pushFromExplosion(knockback);
							}
						}

						if (entity.is(EntityTypeTags.REDIRECTABLE_PROJECTILE) && entity instanceof Projectile projectile) {
							projectile.setOwner(this.damageSource.getEntity());
						}

						entity.onExplosionHit(this.source);
					}
				}
			}
		}
	}
}
