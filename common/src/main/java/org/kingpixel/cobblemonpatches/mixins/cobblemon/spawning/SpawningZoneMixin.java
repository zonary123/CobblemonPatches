package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.spawning.SpawningZone;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.kingpixel.cobblemonpatches.spawning.LazyNearbyBlockList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Optimizes SpawningZone nearbyBlocks with LazyNearbyBlockList and eliminates per-lookup
 * ChunkPos allocations in getStructureCache(BlockPos) using a primitive Long2ObjectOpenHashMap.
 */
@Mixin(value = SpawningZone.class, remap = false)
public abstract class SpawningZoneMixin {

  @Unique
  private Long2ObjectOpenHashMap<SpawnablePosition.StructureChunkCache> cobblemonPatches$fastStructureCaches;

  /**
   * @author CobblemonPatches
   * @reason Avoids allocating a new ChunkPos object on every structure check during spawning.
   */
  @Overwrite
  public final SpawnablePosition.StructureChunkCache getStructureCache(BlockPos pos) {
    Long2ObjectOpenHashMap<SpawnablePosition.StructureChunkCache> map = this.cobblemonPatches$fastStructureCaches;
    if (map == null) {
      map = new Long2ObjectOpenHashMap<>(8);
      this.cobblemonPatches$fastStructureCaches = map;
    }
    long chunkKey = ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    SpawnablePosition.StructureChunkCache cache = map.get(chunkKey);
    if (cache == null) {
      cache = new SpawnablePosition.StructureChunkCache();
      map.put(chunkKey, cache);
    }
    return cache;
  }

  /**
   * @author CobblemonPatches
   * @reason Replaces eager cube scanning and CallbackInfoReturnable allocation with LazyNearbyBlockList.
   */
  @Overwrite
  public final List<BlockState> nearbyBlocks(
      int centerX,
      int centerY,
      int centerZ,
      int maxHorizontalRadius,
      int maxVerticalRadius
  ) {
    return new LazyNearbyBlockList(
        (SpawningZone) (Object) this,
        centerX,
        centerY,
        centerZ,
        maxHorizontalRadius,
        maxVerticalRadius
    );
  }
}
