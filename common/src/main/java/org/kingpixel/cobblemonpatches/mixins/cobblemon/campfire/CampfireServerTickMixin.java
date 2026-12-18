package org.kingpixel.cobblemonpatches.mixins.cobblemon.campfire;

import com.cobblemon.mod.common.block.campfirepot.CampfireBlock;
import com.cobblemon.mod.common.block.entity.CampfireBlockEntity;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.kingpixel.cobblemonpatches.PatchesUtil;
import org.kingpixel.cobblemonpatches.util.CacheLifecycle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optimizes CampfireBlockEntity.Companion.serverTick to avoid expensive per-tick recipe lookups
 * while keeping full correctness across lid toggles, DataComponent changes, chunk reloads, and
 * datapack reloads.
 */
@Mixin(value = CampfireBlockEntity.Companion.class, remap = false)
public abstract class CampfireServerTickMixin {

  /**
   * Main-thread cache per campfire entity.
   * Value array: [0] = Long fingerprint (items, counts, components, lid state),
   * [1] = Boolean.TRUE if a recipe is active, else null.
   */
  @Unique
  private static final WeakHashMap<CampfireBlockEntity, Object[]> RECIPE_CACHE = new WeakHashMap<>();

  @Unique
  private static int cobblemonPatches$lastReloadGeneration = -1;

  static {
    CacheLifecycle.registerServerStopHook(() -> {
      RECIPE_CACHE.clear();
      cobblemonPatches$lastReloadGeneration = -1;
    });
  }

  @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$optimizeServerTick(
      Level world,
      BlockPos pos,
      BlockState state,
      CampfireBlockEntity entity,
      CallbackInfo ci
  ) {
    if (world.isClientSide) {
      ci.cancel();
      return;
    }

    int generation = CacheLifecycle.getBerryReloadGeneration();
    if (generation != cobblemonPatches$lastReloadGeneration) {
      RECIPE_CACHE.clear();
      cobblemonPatches$lastReloadGeneration = generation;
    }

    CampfireBlockEntityAccessor accessor = (CampfireBlockEntityAccessor) (Object) entity;
    if (Objects.isNull(accessor)) {
      PatchesUtil.LOGGER.error("CampfireBlockEntityAccessor is null for entity at {} in world {}", pos, world);
      return;
    }

    boolean lidClosed = state.getValue(CampfireBlock.Companion.getLID());
    int progress = accessor.cobblemonPatches$getCookingProgress();
    int totalTime = accessor.cobblemonPatches$getCookingTotalTime();

    if (lidClosed && progress > 0 && progress + 2 < totalTime) {
      long fingerprint = cobblemonPatches$computeFingerprint(entity, true);
      Object[] cached = RECIPE_CACHE.get(entity);

      if (cached == null || (long) cached[0] != fingerprint || cached[1] != Boolean.TRUE) {
        return;
      }

      accessor.cobblemonPatches$setCookingProgress(progress + 2);
      ci.cancel();
      return;
    }

    if (progress == 0) {
      long fingerprint = cobblemonPatches$computeFingerprint(entity, lidClosed);
      Object[] cached = RECIPE_CACHE.get(entity);
      if (cached != null && (long) cached[0] == fingerprint && cached[1] == null) {
        ci.cancel();
        return;
      }
    }
  }

  @Inject(method = "serverTick", at = @At("RETURN"))
  private void cobblemonPatches$cacheAfterTick(
      Level world,
      BlockPos pos,
      BlockState state,
      CampfireBlockEntity entity,
      CallbackInfo ci
  ) {
    if (world.isClientSide) {
      return;
    }

    CampfireBlockEntityAccessor accessor = (CampfireBlockEntityAccessor) (Object) entity;
    if (Objects.isNull(accessor)) {
      PatchesUtil.LOGGER.error("CampfireBlockEntityAccessor is null for entity at {} in world {}", pos, world);
      return;
    }

    boolean lidClosed = entity.getBlockState().getValue(CampfireBlock.Companion.getLID());
    long fingerprint = cobblemonPatches$computeFingerprint(entity, lidClosed);
    int currentProgress = accessor.cobblemonPatches$getCookingProgress();
    boolean hasRecipe = currentProgress > 0;

    if (!hasRecipe) {
      Object[] previousCache = RECIPE_CACHE.get(entity);
      if (previousCache != null && previousCache[1] == Boolean.TRUE) {
        RECIPE_CACHE.remove(entity);
        return;
      }
    }

    RECIPE_CACHE.put(entity, new Object[]{fingerprint, hasRecipe ? Boolean.TRUE : null});
  }

  @Unique
  private static long cobblemonPatches$computeFingerprint(CampfireBlockEntity entity, boolean lidClosed) {
    long hash = lidClosed ? 17L : 31L;
    int size = entity.getContainerSize();
    for (int i = 0; i < size; i++) {
      ItemStack stack = entity.getItem(i);
      if (stack.isEmpty()) {
        hash = hash * 31L;
      } else {
        long itemHash = System.identityHashCode(stack.getItem()) * 37L
            + stack.getCount() * 13L
            + stack.getComponentsPatch().hashCode();
        hash = hash * 31L + itemHash;
      }
    }
    return hash;
  }
}
