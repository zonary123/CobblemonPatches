package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.spawning.condition.CompositeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates ArrayList.iterator() allocations in SpawnDetail.isSatisfiedBy() by using
 * indexed loops over conditions and anticonditions.
 */
@Mixin(value = SpawnDetail.class, remap = false)
public abstract class SpawnDetailMixin {

  @Shadow private List<SpawningCondition<?>> conditions;
  @Shadow private List<SpawningCondition<?>> anticonditions;
  @Shadow private CompositeSpawningCondition compositeCondition;

  @Inject(method = "isSatisfiedBy", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$fastIsSatisfiedBy(
      SpawnablePosition spawnablePosition,
      CallbackInfoReturnable<Boolean> cir
  ) {
    SpawnDetail self = (SpawnDetail) (Object) this;
    if (!spawnablePosition.preFilter(self)) {
      cir.setReturnValue(false);
      return;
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
        cir.setReturnValue(false);
        return;
      }
    }

    List<SpawningCondition<?>> anti = this.anticonditions;
    int antiCount = anti.size();
    for (int i = 0; i < antiCount; i++) {
      if (anti.get(i).isSatisfiedBy(spawnablePosition)) {
        cir.setReturnValue(false);
        return;
      }
    }

    if (this.compositeCondition != null && !this.compositeCondition.satisfiedBy(spawnablePosition)) {
      cir.setReturnValue(false);
      return;
    }

    cir.setReturnValue(spawnablePosition.postFilter(self));
  }
}
