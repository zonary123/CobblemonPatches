package org.kingpixel.cobblemonpatches.spawning;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * Unpacked immutable pair holding either a resolved ResourceLocation or a TagKey,
 * avoiding repeated Either.left()/Optional allocations on hot lookup paths.
 */
public record ParsedIdOrTag<T>(ResourceLocation id, TagKey<T> tag) {
}
