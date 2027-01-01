package org.kingpixel.cobblemonpatches.mixins.cobblemon.berry;

import com.cobblemon.mod.common.api.berry.Berries;
import com.cobblemon.mod.common.api.berry.Berry;
import com.cobblemon.mod.common.block.BerryBlock;
import net.minecraft.resources.ResourceLocation;
import org.kingpixel.cobblemonpatches.cache.BerryCacheEntry;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link BerryBlock} to atomically cache the resolved {@link Berry} model instance
 * per reload generation, safely supporting concurrent chunk-meshing threads and client/server reloads.
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = BerryBlock.class, remap = false)
public abstract class BerryBlockMixin {
  @Final @Shadow private ResourceLocation berryIdentifier;
  @Unique private volatile BerryCacheEntry cobblemonPatches$cachedBerry;

  /**
   * Returns the cached {@link Berry} for the active reload generation, or resolves it fresh.
   *
   * @param cir callback returnable
   */
  @Inject(method = "berry", at = @At("HEAD"), cancellable = true)
  private void berryBlockMixin$Berry(CallbackInfoReturnable<Berry> cir) {
    int generation = CacheLifecycle.getBerryReloadGeneration();
    BerryCacheEntry cached = this.cobblemonPatches$cachedBerry;
    if (cached != null && cached.generation() == generation) {
      cir.setReturnValue(cached.berry());
      return;
    }
    Berry resolved = Berries.getByIdentifier(this.berryIdentifier);
    if (resolved != null) {
      this.cobblemonPatches$cachedBerry = new BerryCacheEntry(resolved, generation);
    }
    cir.setReturnValue(resolved);
  }
}
