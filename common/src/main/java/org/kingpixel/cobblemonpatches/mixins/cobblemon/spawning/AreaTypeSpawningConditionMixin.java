package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.condition.AreaTypeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.cobblemon.mod.common.api.spawning.position.AreaSpawnablePosition;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates ArrayList.iterator() allocations in AreaTypeSpawningCondition.fits() by using
 * indexed loops over neededNearbyBlocks and nearbyBlockHolders.
 */
@Mixin(value = AreaTypeSpawningCondition.class, remap = false)
public abstract class AreaTypeSpawningConditionMixin<T extends AreaSpawnablePosition> extends SpawningCondition<T> {

  @Shadow private Integer minHeight;
  @Shadow private Integer maxHeight;
  @Shadow private List<RegistryLikeCondition<Block>> neededNearbyBlocks;

  @Inject(
      method = "fits(Lcom/cobblemon/mod/common/api/spawning/position/AreaSpawnablePosition;)Z",
      at = @At("HEAD"),
      cancellable = true
  )
  private void cobblemonPatches$fastAreaFits(T spawnablePosition, CallbackInfoReturnable<Boolean> cir) {
    if (!super.fits(spawnablePosition)) {
      cir.setReturnValue(false);
      return;
    }

    if (this.minHeight != null && spawnablePosition.getHeight() < this.minHeight) {
      cir.setReturnValue(false);
      return;
    }

    if (this.maxHeight != null && spawnablePosition.getHeight() > this.maxHeight) {
      cir.setReturnValue(false);
      return;
    }

    List<RegistryLikeCondition<Block>> needed = this.neededNearbyBlocks;
    if (needed != null && !needed.isEmpty()) {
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
        cir.setReturnValue(false);
        return;
      }
    }

    cir.setReturnValue(true);
  }
}
