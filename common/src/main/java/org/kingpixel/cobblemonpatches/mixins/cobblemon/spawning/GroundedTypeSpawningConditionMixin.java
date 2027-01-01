package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.condition.GroundedTypeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.position.GroundedSpawnablePosition;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import org.kingpixel.cobblemonpatches.spawning.FastAreaSpawningCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Eliminates CallbackInfoReturnable boxing, ArrayList.iterator() allocations, and redundant
 * height re-checks in GroundedTypeSpawningCondition.fits().
 */
@Mixin(value = GroundedTypeSpawningCondition.class, remap = false)
public abstract class GroundedTypeSpawningConditionMixin {

  @Shadow private List<RegistryLikeCondition<Block>> neededBaseBlocks;

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for GroundedTypeSpawningCondition.fits() avoiding
   *         CallbackInfoReturnable, Boolean boxing, and list iterators on the spawning hot path.
   */
  @Overwrite
  protected boolean fits(GroundedSpawnablePosition spawnablePosition) {
    if (!((FastAreaSpawningCondition) this).cobblemonPatches$areaFits(spawnablePosition)) {
      return false;
    }

    List<RegistryLikeCondition<Block>> baseBlocks = this.neededBaseBlocks;
    if (baseBlocks != null) {
      if (baseBlocks.isEmpty()) {
        return false;
      }
      Holder<Block> baseHolder = spawnablePosition.getBaseBlockHolder();
      boolean matched = false;
      for (int i = 0; i < baseBlocks.size(); i++) {
        if (baseBlocks.get(i).fits(baseHolder)) {
          matched = true;
          break;
        }
      }
      if (!matched) {
        return false;
      }
    }

    return true;
  }
}
