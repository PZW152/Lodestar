package dev.lodestar.mixin.ai.poi;

import dev.lodestar.util.SectionColumnIndex;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiSection;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Villager AI (AcquirePoi, sleeping, job sites, gossip, raids, portals) searches points of interest
 * through getInSquare, which vanilla implements as nested boxed streams over a (2*(r/16+1)+1)^2 chunk area,
 * i.e. 81 chunk columns x every section for the usual 48-block radius.
 * This version visits only the chunk columns the square actually overlaps (49 for r=48), uses plain loops,
 * and tests the square bounds before allocating anything. Iteration order (z outer, x inner, sections bottom-up,
 * records in their set order) is identical, so every caller sees the same records in the same order.
 */
@Mixin(PoiManager.class)
public abstract class PoiManagerMixin {
	@SuppressWarnings("unchecked")
	private Optional<PoiSection> lodestar$section(long pos) {
		return ((SectionStorageAccessor<PoiSection>) (Object) this).lodestar$getOrLoad(pos);
	}

	private LevelHeightAccessor lodestar$height() {
		return ((SectionStorageHeightAccessor) (Object) this).lodestar$levelHeightAccessor();
	}

	/**
	 * @author Lodestar
	 * @reason allocation-free POI square search over only the overlapped chunk columns
	 */
	@Overwrite
	public Stream<PoiRecord> getInSquare(final Predicate<Holder<PoiType>> predicate, final BlockPos center, final int radius, final PoiManager.Occupancy occupancy) {
		final int cx = center.getX();
		final int cz = center.getZ();
		final int minX = cx - radius, maxX = cx + radius, minZ = cz - radius, maxZ = cz + radius;
		final LevelHeightAccessor height = this.lodestar$height();
		final int minSy = height.getMinSectionY(), maxSy = height.getMaxSectionY();
		@SuppressWarnings("unchecked")
		final Predicate<PoiRecord> occ = (Predicate<PoiRecord>) occupancy.getTest();
		final SectionColumnIndex index = (SectionColumnIndex) (Object) this;
		ArrayList<PoiRecord> out = new ArrayList<>();
		for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
			for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
				if (index.lodestar$isColumnKnownEmpty(chunkX, chunkZ, minSy)) continue;
				for (int sy = minSy; sy <= maxSy; sy++) {
					Optional<PoiSection> section = this.lodestar$section(SectionPos.asLong(chunkX, sy, chunkZ));
					if (section.isEmpty()) continue;
					for (Map.Entry<Holder<PoiType>, Set<PoiRecord>> e : ((PoiSectionAccessor) section.get()).lodestar$byType().entrySet()) {
						if (!predicate.test(e.getKey())) continue;
						for (PoiRecord record : e.getValue()) {
							BlockPos pos = record.getPos();
							int x = pos.getX(), z = pos.getZ();
							if (x >= minX && x <= maxX && z >= minZ && z <= maxZ && occ.test(record)) {
								out.add(record);
							}
						}
					}
				}
			}
		}
		return out.stream();
	}

	/**
	 * @author Lodestar
	 * @reason loop instead of boxed IntStream + Optional stream per section
	 */
	@Overwrite
	public Stream<PoiRecord> getInChunk(final Predicate<Holder<PoiType>> predicate, final ChunkPos chunkPos, final PoiManager.Occupancy occupancy) {
		final LevelHeightAccessor height = this.lodestar$height();
		@SuppressWarnings("unchecked")
		final Predicate<PoiRecord> occ = (Predicate<PoiRecord>) occupancy.getTest();
		ArrayList<PoiRecord> out = new ArrayList<>();
		if (((SectionColumnIndex) (Object) this).lodestar$isColumnKnownEmpty(chunkPos.x(), chunkPos.z(), height.getMinSectionY())) return out.stream();
		for (int sy = height.getMinSectionY(); sy <= height.getMaxSectionY(); sy++) {
			Optional<PoiSection> section = this.lodestar$section(SectionPos.of(chunkPos, sy).asLong());
			if (section.isEmpty()) continue;
			for (Map.Entry<Holder<PoiType>, Set<PoiRecord>> e : ((PoiSectionAccessor) section.get()).lodestar$byType().entrySet()) {
				if (!predicate.test(e.getKey())) continue;
				for (PoiRecord record : e.getValue()) {
					if (occ.test(record)) out.add(record);
				}
			}
		}
		return out.stream();
	}
}
