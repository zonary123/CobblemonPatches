package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition;
import com.cobblemon.mod.common.api.spawning.condition.AreaTypeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.condition.GroundedTypeSpawningCondition;
import com.cobblemon.mod.common.api.spawning.position.GroundedSpawnablePosition;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates ArrayList.iterator() allocations and redundant height re-checks in
 * GroundedTypeSpawningCondition.fits().
 */
@Mixin(value = GroundedTypeSpawningCondition.class, remap = false)
public abstract class GroundedTypeSpawningConditionMixin<T extends GroundedSpawnablePosition>
    extends AreaTypeSpawningCondition<T> {

  @Shadow private List<RegistryLikeCondition<Block>> neededBaseBlocks;

  @Inject(
      method = "fits(Lcom/cobblemon/mod/common/api/spawning/position/GroundedSpawnablePosition;)Z",
      at = @At("HEAD"),
      cancellable = true
  )
  private void cobblemonPatches$fastGroundedFits(T spawnablePosition, CallbackInfoReturnable<Boolean> cir) {
    if (!super.fits(spawnablePosition)) {
      cir.setReturnValue(false);
      return;
    }

    List<RegistryLikeCondition<Block>> baseBlocks = this.neededBaseBlocks;
    if (baseBlocks != null && !baseBlocks.isEmpty()) {
      Holder<Block> baseHolder = spawnablePosition.getBaseBlockHolder();
      boolean matched = false;
      for (int i = 0; i < baseBlocks.size(); i++) {
        if (baseBlocks.get(i).fits(baseHolder)) {
          matched = true;
          break;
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
