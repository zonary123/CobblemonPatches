package org.kingpixel.cobblemonpatches.mixins.cobblemon.campfire;

import com.cobblemon.mod.common.block.campfirepot.CampfireBlock;
import com.cobblemon.mod.common.block.entity.CampfireBlockEntity;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.kingpixel.cobblemonpatches.cache.CampfireRecipeCache;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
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

  @Unique
  private static final WeakHashMap<CampfireBlockEntity, CampfireRecipeCache> RECIPE_CACHE = new WeakHashMap<>();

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
    boolean lidClosed = state.getValue(CampfireBlock.Companion.getLID());
    int progress = accessor.cobblemonPatches$getCookingProgress();
    int totalTime = accessor.cobblemonPatches$getCookingTotalTime();

    long fingerprint = cobblemonPatches$computeFingerprint(entity, lidClosed);
    CampfireRecipeCache cache = RECIPE_CACHE.computeIfAbsent(entity, ignored -> new CampfireRecipeCache());
    CampfireRecipeCache.Action action = cache.beginTick(fingerprint, lidClosed, progress, totalTime);
    if (action == CampfireRecipeCache.Action.ADVANCE) {
      accessor.cobblemonPatches$setCookingProgress(progress + 2);
    }
    if (action != CampfireRecipeCache.Action.CHECK_RECIPE) {
      ci.cancel();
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

    CampfireRecipeCache cache = RECIPE_CACHE.get(entity);
    if (cache == null) {
      return;
    }

    CampfireBlockEntityAccessor accessor = (CampfireBlockEntityAccessor) (Object) entity;
    boolean lidClosed = entity.getBlockState().getValue(CampfireBlock.Companion.getLID());
    long fingerprint = cobblemonPatches$computeFingerprint(entity, lidClosed);
    cache.endTick(fingerprint, accessor.cobblemonPatches$getCookingProgress());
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
