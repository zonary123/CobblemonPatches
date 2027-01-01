package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.CobblemonBlocks;
import com.cobblemon.mod.common.CobblemonPoiTypes;
import com.cobblemon.mod.common.api.spawning.influence.SaccharineLogSlatheredInfluence;
import com.cobblemon.mod.common.api.spawning.influence.SpatialSpawningZoneInfluence;
import com.cobblemon.mod.common.api.spawning.influence.SpawningZoneInfluence;
import com.cobblemon.mod.common.api.spawning.prospecting.SaccharineLogSlatheredDetector;
import com.cobblemon.mod.common.api.spawning.spawner.Spawner;
import com.cobblemon.mod.common.api.spawning.spawner.SpawningZoneInput;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.kingpixel.cobblemonpatches.cache.DetectorCacheKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Optimizes {@link SaccharineLogSlatheredDetector} by caching only immutable POI {@link BlockPos}
 * positions per 3D chunk section for 5 seconds, verifying each block is still
 * {@code SACCHARINE_LOG_SLATHERED}, and instantiating a fresh {@link SaccharineLogSlatheredInfluence}
 * so honey consumption and Shiny/Alpha/HA rolls can never be exploited after breaking or re-slathering a log.
 */
@Mixin(value = SaccharineLogSlatheredDetector.class, remap = false)
public abstract class SaccharineLogSlatheredDetectorMixin {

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
   * @reason Caches POI positions per 3D chunk section while validating live block state and
   *         creating fresh one-shot influences.
   */
  @Overwrite
  public List<SpawningZoneInfluence> detectFromInput(Spawner spawner, SpawningZoneInput input) {
    ServerLevel world = input.getWorld();
    int halfLength = input.getLength() / 2;
    int halfHeight = input.getHeight() / 2;
    int halfWidth = input.getWidth() / 2;
    double zoneRadius = Math.sqrt(halfLength * halfLength + halfHeight * halfHeight + halfWidth * halfWidth);
    int searchRadius = SaccharineLogSlatheredDetector.RANGE + (int) Math.ceil(zoneRadius);

    DetectorCacheKey key = DetectorCacheKey.of(world, input.getCenter(), searchRadius);
    List<BlockPos> cachedPositions = cobblemonPatches$POS_CACHE.getIfPresent(key);

    if (cachedPositions == null) {
      int paddedRadius = searchRadius + DetectorCacheKey.SECTION_RADIUS_PADDING;
      cachedPositions = world.getPoiManager()
          .findAll(
              holder -> holder.is(CobblemonPoiTypes.SACCHARINE_LOG_SLATHERED_KEY),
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
      if (world.isLoaded(pos) && world.getBlockState(pos).is(CobblemonBlocks.SACCHARINE_LOG_SLATHERED)) {
        influences.add(new SpatialSpawningZoneInfluence(
            pos,
            SaccharineLogSlatheredDetector.RANGE,
            new SaccharineLogSlatheredInfluence(pos)
        ));
      }
    }
    return influences;
  }
}
