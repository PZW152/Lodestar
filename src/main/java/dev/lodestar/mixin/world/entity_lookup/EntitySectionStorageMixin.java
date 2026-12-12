package dev.lodestar.mixin.world.entity_lookup;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSortedSet;
import net.minecraft.core.SectionPos;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Every entity query (AI sensors, entity collisions, item pickup, projectiles...) goes through here.
 * Vanilla iterates, for each section-X in the box, an AVL-tree slice holding every entity section with that X
 * anywhere in the world, filtering by Y/Z afterwards. For small boxes we instead look the covered sections up
 * directly in the hash map. The visiting order is reproduced exactly: X ascending, then Z and Y in the
 * unsigned order of their packed bits (which is how the sorted set orders them).
 */
@Mixin(EntitySectionStorage.class)
public abstract class EntitySectionStorageMixin<T extends EntityAccess> {
	@Unique private static final int LODESTAR$DIRECT_LIMIT = 128;

	@Shadow @Final private Long2ObjectMap<EntitySection<T>> sections;
	@Shadow @Final private LongSortedSet sectionIds;

	/**
	 * @author Lodestar
	 * @reason direct section lookups for small boxes, identical visiting order
	 */
	@Overwrite
	public void forEachAccessibleNonEmptySection(final AABB bb, final AbortableIterationConsumer<EntitySection<T>> output) {
		int xMin = SectionPos.posToSectionCoord(bb.minX - 2.0);
		int yMin = SectionPos.posToSectionCoord(bb.minY - 4.0);
		int zMin = SectionPos.posToSectionCoord(bb.minZ - 2.0);
		int xMax = SectionPos.posToSectionCoord(bb.maxX + 2.0);
		int yMax = SectionPos.posToSectionCoord(bb.maxY + 0.0);
		int zMax = SectionPos.posToSectionCoord(bb.maxZ + 2.0);

		long volume = (long) (xMax - xMin + 1) * (yMax - yMin + 1) * (zMax - zMin + 1);
		if (volume > 0 && volume <= LODESTAR$DIRECT_LIMIT) {
			if (this.sections.isEmpty()) return;
			for (int x = xMin; x <= xMax; x++) {
				// unsigned order of the packed coordinate: non-negative values first, then negative ones
				int zSplit = (zMin < 0 && zMax >= 0) ? 0 : zMin;
				for (int pass = 0; pass < 2; pass++) {
					int zFrom = pass == 0 ? zSplit : zMin;
					int zTo = pass == 0 ? zMax : -1;
					if (pass == 1 && zSplit == zMin) break;
					for (int z = zFrom; z <= zTo; z++) {
						int ySplit = (yMin < 0 && yMax >= 0) ? 0 : yMin;
						for (int ypass = 0; ypass < 2; ypass++) {
							int yFrom = ypass == 0 ? ySplit : yMin;
							int yTo = ypass == 0 ? yMax : -1;
							if (ypass == 1 && ySplit == yMin) break;
							for (int y = yFrom; y <= yTo; y++) {
								EntitySection<T> section = this.sections.get(SectionPos.asLong(x, y, z));
								if (section != null && !section.isEmpty() && section.getStatus().isAccessible() && output.accept(section).shouldAbort()) {
									return;
								}
							}
						}
					}
				}
			}
			return;
		}

		for (int x = xMin; x <= xMax; x++) {
			long lowestAbsoluteSectionKey = SectionPos.asLong(x, 0, 0);
			long highestAbsoluteSectionKey = SectionPos.asLong(x, -1, -1);
			LongIterator it = this.sectionIds.subSet(lowestAbsoluteSectionKey, highestAbsoluteSectionKey + 1L).iterator();
			while (it.hasNext()) {
				long sectionKey = it.nextLong();
				int y = SectionPos.y(sectionKey);
				int z = SectionPos.z(sectionKey);
				if (y >= yMin && y <= yMax && z >= zMin && z <= zMax) {
					EntitySection<T> entitySection = this.sections.get(sectionKey);
					if (entitySection != null && !entitySection.isEmpty() && entitySection.getStatus().isAccessible() && output.accept(entitySection).shouldAbort()) {
						return;
					}
				}
			}
		}
	}
}
