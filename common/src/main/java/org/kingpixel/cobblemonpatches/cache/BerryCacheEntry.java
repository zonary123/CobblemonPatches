package org.kingpixel.cobblemonpatches.cache;

import com.cobblemon.mod.common.api.berry.Berry;

/**
 * Immutable cache entry pairing a resolved {@link Berry} with the reload generation it came from.
 *
 * @param berry      the resolved berry definition
 * @param generation the reload generation at lookup time
 */
public record BerryCacheEntry(Berry berry, int generation) {
}
