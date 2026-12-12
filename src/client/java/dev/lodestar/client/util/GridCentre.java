package dev.lodestar.client.util;

/**
 * Centre of a render-section grid and the slot of its low edge on each axis. Immutable, so a reader on another thread
 * (the occlusion graph is rebuilt on worker threads) always sees a matching centre and base: the grid swaps the whole
 * object in one reference write. Final fields make the publication safe without volatile.
 */
public record GridCentre(int cx, int cz, int baseX, int baseZ) {
}
