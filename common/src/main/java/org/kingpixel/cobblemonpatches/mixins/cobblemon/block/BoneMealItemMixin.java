package org.kingpixel.cobblemonpatches.mixins.cobblemon.block;

import com.cobblemon.mod.common.block.SaccharineLeafBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents Bone Meal (used by players or dispensers) from advancing honey stages on
 * {@link SaccharineLeafBlock} when {@code disableSaccharineLeavesBonemeal} is enabled,
 * while preserving vanilla Bee and Combee pollination which invoke
 * {@code BonemealableBlock#performBonemeal} directly.
 */
@Mixin(value = BoneMealItem.class, priority = 1500)
public abstract class BoneMealItemMixin {

  @Inject(
      method = "growCrop(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
      at = @At("HEAD"),
      cancellable = true,
      require = 0
  )
  private static void cobblemonPatches$blockSaccharineLeafBonemeal(
      ItemStack stack,
      Level level,
      BlockPos pos,
      CallbackInfoReturnable<Boolean> cir
  ) {
    if (CobblemonPatches.getConfig().isDisableSaccharineLeavesBonemeal()
        && level.getBlockState(pos).getBlock() instanceof SaccharineLeafBlock) {
      cir.setReturnValue(false);
    }
  }
}
