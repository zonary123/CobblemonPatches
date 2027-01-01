package org.kingpixel.cobblemonpatches.cache;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Cache key identifying a 16x16x16 chunk section and POI search radius within a dimension
 * for spawning influence detector caching.
 *
 * @param dimension    the world identifier
 * @param chunkX       chunk X coordinate
 * @param sectionY     chunk section Y coordinate
 * @param chunkZ       chunk Z coordinate
 * @param searchRadius base POI search radius requested by the detector
 */
public record DetectorCacheKey(
    ResourceLocation dimension,
    int chunkX,
    int sectionY,
    int chunkZ,
    int searchRadius
) {

  /**
   * Maximum distance from any point inside a 16x16x16 chunk section to its center
   * ({@code ceil(sqrt(8^2 + 8^2 + 8^2)) = 14}).
   */
  public static final int SECTION_RADIUS_PADDING = 14;

  /**
   * Constructs a cache key from the given level, spawning zone center, and base search radius.
   */
  public static DetectorCacheKey of(ServerLevel world, Vec3 center, int searchRadius) {
    ResourceLocation dimension = world.dimension().location();
    int chunkX = ((int) Math.floor(center.x())) >> 4;
    int sectionY = ((int) Math.floor(center.y())) >> 4;
    int chunkZ = ((int) Math.floor(center.z())) >> 4;
    return new DetectorCacheKey(dimension, chunkX, sectionY, chunkZ, searchRadius);
  }

  /**
   * Returns the center {@link BlockPos} of this 16x16x16 chunk section.
   */
  public BlockPos sectionCenter() {
    return new BlockPos((this.chunkX << 4) + 8, (this.sectionY << 4) + 8, (this.chunkZ << 4) + 8);
  }
}
