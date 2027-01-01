package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.CobblemonPoiTypes;
import com.cobblemon.mod.common.api.spawning.influence.SpawningZoneInfluence;
import com.cobblemon.mod.common.api.spawning.influence.detector.HabitatBlockDetector;
import com.cobblemon.mod.common.api.spawning.spawner.Spawner;
import com.cobblemon.mod.common.api.spawning.spawner.SpawningZoneInput;
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.kingpixel.cobblemonpatches.cache.DetectorCacheKey;
import org.kingpixel.cobblemonpatches.spawning.HabitatZoneInfluence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Optimizes {@link HabitatBlockDetector} by caching only immutable POI {@link BlockPos} positions
 * per 3D chunk section for 5 seconds, preserving Cobblemon's full configurable search range,
 * avoiding {@link ServerLevel} / {@link BlockEntity} cache retention, and validating every live
 * {@link HabitatBlockEntity} and its spawner-specific influential range on each lookup.
 */
@Mixin(value = HabitatBlockDetector.class, remap = false)
public abstract class HabitatBlockDetectorMixin {

  @Unique
  private static final Cache<DetectorCacheKey, List<BlockPos>> cobblemonPatches$POS_CACHE = Caffeine.newBuilder()
      .expireAfterWrite(5, TimeUnit.SECONDS)
      .maximumSize(512)
      .build();

  static {
    CacheLifecycle.registerServerStopHook(cobblemonPatches$POS_CACHE::invalidateAll);
    CacheLifecycle.registerLevelUnloadHook(level -> {
      ResourceLocation dimension = level.dimension().location();
      cobblemonPatches$POS_CACHE.asMap().keySet().removeIf(key -> dimension.equals(key.dimension()));
    });
  }

  /**
   * @author CobblemonPatches
   * @reason Caches immutable Habitat POI positions per chunk section while resolving live
   *         HabitatBlockEntities and their exact per-spawner influential ranges.
   */
  @Overwrite
  public List<SpawningZoneInfluence> detectFromInput(Spawner spawner, SpawningZoneInput input) {
    ServerLevel world = input.getWorld();
    int searchRadius = Math.max(128, Math.max(input.getLength() * 2, input.getHeight() * 2));
    DetectorCacheKey key = DetectorCacheKey.of(world, input.getCenter(), searchRadius);
    List<BlockPos> cachedPositions = cobblemonPatches$POS_CACHE.getIfPresent(key);

    if (cachedPositions == null) {
      int paddedRadius = searchRadius + DetectorCacheKey.SECTION_RADIUS_PADDING;
      cachedPositions = world.getPoiManager()
          .findAll(
              holder -> holder.is(CobblemonPoiTypes.HABITAT_BLOCK_KEY),
              pos -> true,
              key.sectionCenter(),
              paddedRadius,
              PoiManager.Occupancy.ANY
          )
          .map(BlockPos::immutable)
          .toList();
      cobblemonPatches$POS_CACHE.put(key, cachedPositions);
    }

    int count = cachedPositions.size();
    if (count == 0) {
      return new ArrayList<>(0);
    }

    List<SpawningZoneInfluence> influences = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      BlockPos pos = cachedPositions.get(i);
      if (!world.isLoaded(pos)) {
        continue;
      }
      BlockEntity blockEntity = world.getBlockEntity(pos);
      if (blockEntity instanceof HabitatBlockEntity habitat && !habitat.isRemoved()) {
        int range = habitat.getInfluentialRange(spawner);
        if (range > 0) {
          influences.add(new HabitatZoneInfluence(habitat, range));
        }
      }
    }
    return influences;
  }
}
