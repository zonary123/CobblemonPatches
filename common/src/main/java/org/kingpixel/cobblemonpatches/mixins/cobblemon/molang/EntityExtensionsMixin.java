package org.kingpixel.cobblemonpatches.mixins.cobblemon.molang;

import com.cobblemon.mod.common.util.EntityExtensionsKt;
import com.cobblemon.mod.common.util.StringExtensionsKt;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import org.kingpixel.cobblemonpatches.spawning.ParsedIdOrTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Caches parsed ResourceLocation/TagKey pairs for {@link EntityExtensionsKt#hasMemoryFromString}
 * and {@link EntityExtensionsKt#isDoingActivityFromString}, eliminating per-tick string parsing,
 * Either.map() capturing lambdas, and Boolean boxing during Pokemon AI MoLang evaluation.
 */
@Mixin(value = EntityExtensionsKt.class, remap = false)
public abstract class EntityExtensionsMixin {

  @Unique
  private static final Cache<String, ParsedIdOrTag<MemoryModuleType<?>>> cobblemonPatches$MEMORY_CACHE =
      Caffeine.newBuilder()
          .maximumSize(512)
          .build();

  @Unique
  private static final Cache<String, ParsedIdOrTag<Activity>> cobblemonPatches$ACTIVITY_CACHE =
      Caffeine.newBuilder()
          .maximumSize(256)
          .build();

  /**
   * @author CobblemonPatches
   * @reason Avoids per-tick ResourceLocation/TagKey parsing and 4 capturing lambdas per AI MoLang check.
   */
  @Overwrite
  public static boolean hasMemoryFromString(LivingEntity entity, String memory) {
    ParsedIdOrTag<MemoryModuleType<?>> parsed = cobblemonPatches$MEMORY_CACHE.getIfPresent(memory);
    if (parsed == null) {
      Either<ResourceLocation, TagKey<MemoryModuleType<?>>> either =
          StringExtensionsKt.asIdentifierOrTag(memory, Registries.MEMORY_MODULE_TYPE);
      parsed = cobblemonPatches$unpack(either);
      cobblemonPatches$MEMORY_CACHE.put(memory, parsed);
    }
    return parsed.id() != null
        ? EntityExtensionsKt.hasMemory(entity, parsed.id())
        : EntityExtensionsKt.hasMemory(entity, parsed.tag());
  }

  /**
   * @author CobblemonPatches
   * @reason Avoids per-tick ResourceLocation/TagKey parsing and 4 capturing lambdas per AI MoLang check.
   */
  @Overwrite
  public static boolean isDoingActivityFromString(LivingEntity entity, String activity) {
    ParsedIdOrTag<Activity> parsed = cobblemonPatches$ACTIVITY_CACHE.getIfPresent(activity);
    if (parsed == null) {
      Either<ResourceLocation, TagKey<Activity>> either =
          StringExtensionsKt.asIdentifierOrTag(activity, Registries.ACTIVITY);
      parsed = cobblemonPatches$unpack(either);
      cobblemonPatches$ACTIVITY_CACHE.put(activity, parsed);
    }
    return parsed.id() != null
        ? EntityExtensionsKt.isDoingActivity(entity, parsed.id())
        : EntityExtensionsKt.isDoingActivity(entity, parsed.tag());
  }

  @Unique
  private static <T> ParsedIdOrTag<T> cobblemonPatches$unpack(Either<ResourceLocation, TagKey<T>> either) {
    Optional<ResourceLocation> left = either.left();
    if (left.isPresent()) {
      return new ParsedIdOrTag<>(left.get(), null);
    }
    return new ParsedIdOrTag<>(null, either.right().orElseThrow());
  }
}
