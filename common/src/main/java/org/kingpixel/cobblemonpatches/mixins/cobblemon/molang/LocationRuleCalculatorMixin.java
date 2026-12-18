package org.kingpixel.cobblemonpatches.mixins.cobblemon.molang;

import com.cobblemon.mod.common.api.molang.MoLangFunctions;
import com.cobblemon.mod.common.api.molang.ObjectValue;
import com.cobblemon.mod.common.api.spawning.rules.component.LocationRuleCalculator;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Prevents {@link LocationRuleCalculator} from mutating cached world {@link ObjectValue} instances
 * in-place via {@link ObjectValue#setObj(Object)} across dimensions, which would poison cached
 * world structs globally and also cause split-brain WorldMoLangFunctions lambdas in vanilla Cobblemon.
 */
@Mixin(value = LocationRuleCalculator.class, remap = false)
public abstract class LocationRuleCalculatorMixin {

  @Shadow
  private ObjectValue<Holder<Level>> reusableWorldValue;

  @Redirect(
      method = "isAllowedPosition",
      at = @At(
          value = "INVOKE",
          target = "Lcom/cobblemon/mod/common/api/molang/ObjectValue;setObj(Ljava/lang/Object;)V",
          ordinal = 0
      )
  )
  @SuppressWarnings("unchecked")
  private void cobblemonPatches$swapWorldValueSafely(ObjectValue<Object> instance, Object newObj) {
    if (instance == (Object) this.reusableWorldValue && newObj instanceof Holder<?> holder) {
      this.reusableWorldValue = MoLangFunctions.INSTANCE.asWorldMoLangValue((Holder<Level>) holder);
      return;
    }
    instance.setObj(newObj);
  }
}
