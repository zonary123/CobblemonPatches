package org.kingpixel.cobblemonpatches.reactive;

/**
 * Exposes a copy-on-write snapshot array for Cobblemon's PrioritizedList,
 * allowing zero-allocation snapshot iteration during event emission.
 */
public interface PrioritizedListSnapshot {

  Object[] cobblemonPatches$getSnapshot();
}
