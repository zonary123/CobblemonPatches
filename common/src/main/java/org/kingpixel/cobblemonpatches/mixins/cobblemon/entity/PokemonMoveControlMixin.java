package org.kingpixel.cobblemonpatches.mixins.cobblemon.entity;

import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.ai.PokemonMoveControl;
import java.util.EnumSet;
import java.util.Set;
import kotlin.collections.SetsKt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Eliminates per-tick LinkedHashSet and HashMap entry allocations caused by
 * {@code setOf(PoseType.FLY, PoseType.HOVER)} inside {@link PokemonMoveControl#tick()}.
 */
@Mixin(PokemonMoveControl.class)
public abstract class PokemonMoveControlMixin {

  @Unique
  private static final Set<PoseType> cobblemonPatches$FLY_OR_HOVER = EnumSet.of(PoseType.FLY, PoseType.HOVER);

  @Redirect(
      method = "tick",
      at = @At(
          value = "INVOKE",
          target = "Lkotlin/collections/SetsKt;setOf([Ljava/lang/Object;)Ljava/util/Set;",
          remap = false
      )
  )
  private Set<?> cobblemonPatches$reuseFlyOrHoverSet(Object[] elements) {
    if (elements.length == 2 && elements[0] == PoseType.FLY && elements[1] == PoseType.HOVER) {
      return cobblemonPatches$FLY_OR_HOVER;
    }
    return SetsKt.setOf(elements);
  }
}
