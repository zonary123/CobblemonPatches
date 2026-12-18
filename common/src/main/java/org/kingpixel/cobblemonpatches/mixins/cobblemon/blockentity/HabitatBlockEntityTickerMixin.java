package org.kingpixel.cobblemonpatches.mixins.cobblemon.blockentity;

import com.cobblemon.mod.common.api.habitats.spawningstyle.ActivatedHabitatSpawning;
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Optimizes {@link HabitatBlockEntity} ticking by fast-skipping full or empty habitats and
 * throttling continuous 100%-chance ({@code chance >= 1.0f}) {@link ActivatedHabitatSpawning}
 * activations from 20 Hz to 1 Hz (staggered by coordinate hash) while preserving exact vanilla
 * probabilities for {@code chance < 1.0f}, spectators, and force-loaded chunks.
 */
@Mixin(value = HabitatBlockEntity.class, remap = false)
public abstract class HabitatBlockEntityTickerMixin {

  private HabitatBlockEntityTickerMixin() {
  }

  /**
   * Skips activation work when the habitat has no spawn details or is already at its spawn cap,
   * and staggers guaranteed per-tick activations ({@code chance >= 1.0f}) to 1 Hz so invalid or
   * continuous habitats cannot spam zone generation at 20 Hz.
   */
  @WrapOperation(
      method = "TICKER$lambda$0",
      at = @At(
          value = "INVOKE",
          target = "Lcom/cobblemon/mod/common/api/habitats/spawningstyle/ActivatedHabitatSpawning;activate",
          ordinal = 0
      )
  )
  private static void cobblemonPatches$throttleActivatedHabitatSpawning(
      ActivatedHabitatSpawning instance,
      ServerLevel world,
      BlockPos pos,
      Operation<Void> original
  ) {
    HabitatBlockEntity habitat = instance.getHabitatBlockEntity();
    if (habitat.getSpawnDetails().isEmpty()) {
      return;
    }

    int maxSpawns = instance.getMaxSpawns();
    if (maxSpawns != -1 && habitat.getSpawnedEntityIDs().size() >= maxSpawns) {
      return;
    }

    if (instance.getChance() >= 1.0f && Math.floorMod(world.getGameTime() + pos.hashCode(), 20L) != 0L) {
      return;
    }

    original.call(instance, world, pos);
  }
}
