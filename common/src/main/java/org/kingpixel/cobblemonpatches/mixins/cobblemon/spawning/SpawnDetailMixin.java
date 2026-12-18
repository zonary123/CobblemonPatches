package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.spawning.condition.CompositeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Eliminates CallbackInfoReturnable boxing and ArrayList.iterator() allocations in
 * SpawnDetail.isSatisfiedBy() by using indexed loops over conditions and anticonditions.
 */
@Mixin(value = SpawnDetail.class, remap = false)
public abstract class SpawnDetailMixin {

  @Shadow private List<SpawningCondition<?>> conditions;
  @Shadow private List<SpawningCondition<?>> anticonditions;
  @Shadow private CompositeSpawningCondition compositeCondition;

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for SpawnDetail.isSatisfiedBy() avoiding
   *         CallbackInfoReturnable, Boolean boxing, and list iterators on the spawning hot path.
   */
  @Overwrite
  public boolean isSatisfiedBy(SpawnablePosition spawnablePosition) {
    SpawnDetail self = (SpawnDetail) (Object) this;
    if (!spawnablePosition.preFilter(self)) {
      return false;
    }

    List<SpawningCondition<?>> conds = this.conditions;
    int condCount = conds.size();
    if (condCount > 0) {
      boolean matched = false;
      for (int i = 0; i < condCount; i++) {
        if (conds.get(i).isSatisfiedBy(spawnablePosition)) {
          matched = true;
          break;
        }
      }
      if (!matched) {
        return false;
      }
    }

    List<SpawningCondition<?>> anti = this.anticonditions;
    int antiCount = anti.size();
    for (int i = 0; i < antiCount; i++) {
      if (anti.get(i).isSatisfiedBy(spawnablePosition)) {
        return false;
      }
    }

    if (this.compositeCondition != null && !this.compositeCondition.satisfiedBy(spawnablePosition)) {
      return false;
    }

    return spawnablePosition.postFilter(self);
  }
}
