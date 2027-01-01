package org.kingpixel.cobblemonpatches.mixins.cobblemon.blockentity;

import com.cobblemon.mod.common.block.multiblock.FossilMultiblockStructure;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.core.OpsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Mixin into {@link FossilMultiblockStructure} to guarantee safe NBT encoding of fossil machine
 * item stacks using the caller's {@link Codec} and {@link DynamicOps}, preserving enchantments
 * whenever encoding succeeds and falling back to sanitization only on serialization errors.
 */
@Mixin(FossilMultiblockStructure.class)
public abstract class FossilMultiblockStructureMixin {

  /**
   * Safely encodes fossil machine values to NBT using the provided codec and registry DynamicOps,
   * preventing invalid or corrupted stacks from crashing chunk saves.
   */
  @Redirect(
      method = "writeToNbt",
      at = @At(
          value = "INVOKE",
          target = "Lcom/mojang/serialization/Codec;encodeStart(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;",
          remap = false
      )
  )
  @SuppressWarnings("unchecked")
  private <T> DataResult<Tag> cobblemonpatches$encodeItemStackSafe(
      Codec<T> codec,
      DynamicOps<?> ops,
      Object value
  ) {
    DynamicOps<Tag> effectiveOps = ops != null ? (DynamicOps<Tag>) ops : OpsUtil.getOps();
    if (!(value instanceof ItemStack stack)) {
      return codec.encodeStart(effectiveOps, (T) value);
    }

    if (stack.isEmpty() || stack.getCount() <= 0) {
      CobblemonPatches.LOGGER.warn(
          "Skipping invalid fossil machine stack during writeToNbt (item={}, count={})",
          stack.getItem(),
          stack.getCount()
      );
      return DataResult.success(new CompoundTag());
    }

    DataResult<Tag> encoded = codec.encodeStart(effectiveOps, (T) stack);
    if (!encoded.isError()) {
      return encoded;
    }

    if (stack.has(DataComponents.ENCHANTMENTS) || stack.has(DataComponents.STORED_ENCHANTMENTS)) {
      ItemStack sanitized = stack.copy();
      sanitized.remove(DataComponents.ENCHANTMENTS);
      sanitized.remove(DataComponents.STORED_ENCHANTMENTS);
      DataResult<Tag> retry = codec.encodeStart(effectiveOps, (T) sanitized);
      if (!retry.isError()) {
        CobblemonPatches.LOGGER.warn(
            "Recovered FossilMultiblockStructure stack {} by stripping invalid enchantment components",
            stack.getItem()
        );
        return retry;
      }
      encoded = retry;
    }

    CobblemonPatches.LOGGER.error(
        "Failed to encode FossilMultiblockStructure stack {}: {}",
        stack.getItem(),
        encoded.error().map(DataResult.Error::message).orElse("unknown error")
    );
    return DataResult.success(new CompoundTag());
  }
}
