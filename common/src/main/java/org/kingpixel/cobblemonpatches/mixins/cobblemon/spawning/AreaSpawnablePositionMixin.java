package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.spawning.position.AreaSpawnablePosition;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optimizes AreaSpawnablePosition.nearbyBlockTypes by deduplicating Block singletons in a single
 * pass using ReferenceOpenHashSet instead of allocating a growing ArrayList followed by a
 * LinkedHashSet in Kotlin's mapNotNull().distinct().
 */
@Mixin(value = AreaSpawnablePosition.class, remap = false)
public abstract class AreaSpawnablePositionMixin {

  @Inject(method = "nearbyBlockTypes_delegate$lambda$0", at = @At("HEAD"), cancellable = true)
  private static void cobblemonPatches$fastNearbyBlockTypes(
      AreaSpawnablePosition self,
      CallbackInfoReturnable<List<Block>> cir
  ) {
    List<BlockState> nearbyBlocks = self.getNearbyBlocks();
    int size = nearbyBlocks.size();
    if (size == 0) {
      cir.setReturnValue(List.of());
      return;
    }

    ReferenceOpenHashSet<Block> uniqueBlocks = new ReferenceOpenHashSet<>(16);
    for (int i = 0; i < size; i++) {
      BlockState state = nearbyBlocks.get(i);
      if (state != null) {
        Block block = state.getBlock();
        if (block != null) {
          uniqueBlocks.add(block);
        }
      }
    }
    cir.setReturnValue(new ArrayList<>(uniqueBlocks));
  }
}
