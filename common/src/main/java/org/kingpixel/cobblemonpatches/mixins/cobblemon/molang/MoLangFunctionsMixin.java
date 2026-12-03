package org.kingpixel.cobblemonpatches.mixins.cobblemon.molang;

import com.cobblemon.mod.common.api.molang.MoLangFunctions;
import com.cobblemon.mod.common.api.molang.ObjectValue;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches MoLang ObjectValue wrappers per Level instance using weak keys.
 * Prevents rebuilding WorldMoLangFunctions HashMaps and lambdas on every entity AI
 * and player pre-tick MoLang query (e.g., q.entity.world / q.player.world).
 */
@Mixin(value = MoLangFunctions.class, remap = false)
public abstract class MoLangFunctionsMixin {

  @Unique
  private static final Cache<Level, ObjectValue<Holder<Level>>> cobblemonPatches$WORLD_VALUE_CACHE =
      Caffeine.newBuilder()
          .weakKeys()
          .build();

  @Inject(method = "asWorldMoLangValue", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$getCachedWorldMoLangValue(
      Holder<Level> worldHolder,
      CallbackInfoReturnable<ObjectValue<Holder<Level>>> cir
  ) {
    Level level = worldHolder.value();
    if (level == null) {
      return;
    }
    ObjectValue<Holder<Level>> cached = cobblemonPatches$WORLD_VALUE_CACHE.getIfPresent(level);
    if (cached != null) {
      cir.setReturnValue(cached);
    }
  }

  @Inject(method = "asWorldMoLangValue", at = @At("RETURN"))
  private void cobblemonPatches$cacheWorldMoLangValue(
      Holder<Level> worldHolder,
      CallbackInfoReturnable<ObjectValue<Holder<Level>>> cir
  ) {
    Level level = worldHolder.value();
    ObjectValue<Holder<Level>> result = cir.getReturnValue();
    if (level != null && result != null) {
      cobblemonPatches$WORLD_VALUE_CACHE.put(level, result);
    }
  }
}
