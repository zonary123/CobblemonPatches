package org.kingpixel.cobblemonpatches.mixins.cobblemon.pokemon;

import com.cobblemon.mod.common.pokemon.Species;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link Species} to cache computed Showdown identifiers across Pokémon lookups
 * with automatic invalidation whenever {@code name} or {@code resourceIdentifier} changes
 * (including reflective mutations from SpeciesAdditions or network decode).
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = Species.class, remap = false)
public abstract class SpeciesMixin {

  @Shadow private String name;
  @Shadow public ResourceLocation resourceIdentifier;

  @Unique private String showdownIdCache = null;
  @Unique private String cobblemonPatches$cachedName = null;
  @Unique private ResourceLocation cobblemonPatches$cachedResourceId = null;

  /**
   * Returns the cached showdown identifier if {@code name} and {@code resourceIdentifier} are unchanged.
   *
   * @param cir callback returnable
   */
  @Inject(method = "showdownId", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$headShowdownId(CallbackInfoReturnable<String> cir) {
    if (showdownIdCache != null
        && Objects.equals(this.name, cobblemonPatches$cachedName)
        && Objects.equals(this.resourceIdentifier, cobblemonPatches$cachedResourceId)) {
      cir.setReturnValue(showdownIdCache);
    }
  }

  /**
   * Computes, interns, and caches the showdown identifier keyed by current {@code name} and {@code resourceIdentifier}.
   *
   * @param cir callback returnable
   */
  @Inject(method = "showdownId", at = @At("RETURN"))
  private void cobblemonPatches$returnShowdownId(CallbackInfoReturnable<String> cir) {
    String result = cir.getReturnValue();
    if (result != null) {
      showdownIdCache = result.intern();
      cobblemonPatches$cachedName = this.name;
      cobblemonPatches$cachedResourceId = this.resourceIdentifier;
    }
  }
}
