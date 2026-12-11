package dev.zenith.util;

/** Implemented by LevelChunkSection via mixin. */
public interface SectionPathFlags {
	/** True if no block state in this section can make checkNeighbourBlocks return something other than its input. */
	boolean zenith$hasNoPathNeighbourHazards();
}
