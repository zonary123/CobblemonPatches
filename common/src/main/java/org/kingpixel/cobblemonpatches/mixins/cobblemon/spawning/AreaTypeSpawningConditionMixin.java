package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.condition.AreaTypeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.position.AreaSpawnablePosition;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import org.kingpixel.cobblemonpatches.spawning.FastAreaSpawningCondition;
import org.kingpixel.cobblemonpatches.spawning.FastSpawningCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Eliminates CallbackInfoReturnable boxing and ArrayList.iterator() allocations in
 * AreaTypeSpawningCondition.fits() by using indexed loops over neededNearbyBlocks and nearbyBlockHolders.
 */
@Mixin(value = AreaTypeSpawningCondition.class, remap = false)
public abstract class AreaTypeSpawningConditionMixin implements FastAreaSpawningCondition {

  @Shadow private Integer minHeight;
  @Shadow private Integer maxHeight;
  @Shadow private List<RegistryLikeCondition<Block>> neededNearbyBlocks;

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for AreaTypeSpawningCondition.fits() avoiding
   *         CallbackInfoReturnable, Boolean boxing, and list iterators on the spawning hot path.
   */
  @Overwrite
  protected boolean fits(AreaSpawnablePosition spawnablePosition) {
    return cobblemonPatches$areaFits(spawnablePosition);
  }

  @Override
  public boolean cobblemonPatches$areaFits(AreaSpawnablePosition spawnablePosition) {
    if (!((FastSpawningCondition) this).cobblemonPatches$baseFits(spawnablePosition)) {
      return false;
    }

    if (this.minHeight != null && spawnablePosition.getHeight() < this.minHeight) {
      return false;
    }

    if (this.maxHeight != null && spawnablePosition.getHeight() > this.maxHeight) {
      return false;
    }

    List<RegistryLikeCondition<Block>> needed = this.neededNearbyBlocks;
    if (needed != null) {
      if (needed.isEmpty()) {
        return false;
      }
      List<Holder<Block>> nearbyHolders = spawnablePosition.getNearbyBlockHolders();
      int holderCount = nearbyHolders.size();
      boolean matched = false;
      outer:
      for (int i = 0; i < needed.size(); i++) {
        RegistryLikeCondition<Block> condition = needed.get(i);
        for (int j = 0; j < holderCount; j++) {
          if (condition.fits(nearbyHolders.get(j))) {
            matched = true;
            break outer;
          }
        }
      }
      if (!matched) {
        return false;
      }
    }

    return true;
  }
}
