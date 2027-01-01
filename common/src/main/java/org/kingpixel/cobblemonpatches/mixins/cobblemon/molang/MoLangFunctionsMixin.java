package org.kingpixel.cobblemonpatches.mixins.cobblemon.molang;

import com.bedrockk.molang.runtime.MoParams;
import com.bedrockk.molang.runtime.struct.QueryStruct;
import com.cobblemon.mod.common.api.molang.MoLangFunctions;
import com.cobblemon.mod.common.api.molang.ObjectValue;
import com.cobblemon.mod.common.api.molang.function.BiomeMoLangFunctions;
import com.cobblemon.mod.common.api.molang.function.WorldMoLangFunctions;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.Map;
import kotlin.jvm.functions.Function1;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Caches MoLang ObjectValue wrappers for Level and Biome holders using bounded caches cleared on
 * level unload and server stop, preventing memory leaks and repeated World/BiomeMoLangFunctions
 * HashMap rebuilds on every AI and player tick.
 */
@Mixin(value = MoLangFunctions.class, remap = false)
public abstract class MoLangFunctionsMixin {

  @Shadow
  public abstract <T> ObjectValue<Holder<T>> asMoLangValue(Holder<T> holder, ResourceKey<Registry<T>> registryKey);

  @Shadow
  public abstract <T extends QueryStruct> T addFunctionsKt(
      T struct,
      Map<String, ? extends Function1<? super MoParams, ?>> functions
  );

  @Unique
  private static final Cache<Level, ObjectValue<Holder<Level>>> cobblemonPatches$WORLD_VALUE_CACHE =
      Caffeine.newBuilder()
          .weakKeys()
          .maximumSize(64)
          .build();

  @Unique
  private static final Cache<Holder<Biome>, ObjectValue<Holder<Biome>>> cobblemonPatches$BIOME_VALUE_CACHE =
      Caffeine.newBuilder()
          .weakKeys()
          .maximumSize(512)
          .build();

  static {
    CacheLifecycle.registerLevelUnloadHook(cobblemonPatches$WORLD_VALUE_CACHE::invalidate);
    CacheLifecycle.registerServerStopHook(() -> {
      cobblemonPatches$WORLD_VALUE_CACHE.invalidateAll();
      cobblemonPatches$BIOME_VALUE_CACHE.invalidateAll();
    });
  }

  /**
   * @author CobblemonPatches
   * @reason Caches world MoLang ObjectValue per Level without CallbackInfoReturnable allocation overhead.
   */
  @Overwrite
  public final ObjectValue<Holder<Level>> asWorldMoLangValue(Holder<Level> worldHolder) {
    Level level = worldHolder.value();
    if (level != null) {
      ObjectValue<Holder<Level>> cached = cobblemonPatches$WORLD_VALUE_CACHE.getIfPresent(level);
      if (cached != null) {
        return cached;
      }
    }

    ObjectValue<Holder<Level>> created = this.addFunctionsKt(
        this.asMoLangValue(worldHolder, Registries.DIMENSION),
        WorldMoLangFunctions.INSTANCE.attach(worldHolder)
    );
    if (level != null && created != null) {
      cobblemonPatches$WORLD_VALUE_CACHE.put(level, created);
    }
    return created;
  }

  /**
   * @author CobblemonPatches
   * @reason Caches biome MoLang ObjectValue per Biome Holder without rebuilding HashMaps every AI tick.
   */
  @Overwrite
  public final ObjectValue<Holder<Biome>> asBiomeMoLangValue(Holder<Biome> biomeHolder) {
    ObjectValue<Holder<Biome>> cached = cobblemonPatches$BIOME_VALUE_CACHE.getIfPresent(biomeHolder);
    if (cached != null) {
      return cached;
    }

    ObjectValue<Holder<Biome>> created = this.addFunctionsKt(
        this.asMoLangValue(biomeHolder, Registries.BIOME),
        BiomeMoLangFunctions.INSTANCE.attach(biomeHolder)
    );
    if (created != null) {
      cobblemonPatches$BIOME_VALUE_CACHE.put(biomeHolder, created);
    }
    return created;
  }
}
