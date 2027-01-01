package org.kingpixel.cobblemonpatches.mixins.cobblemon.pokemon;

import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Species;
import java.util.List;
import java.util.Objects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link FormData} to cache calculated Showdown identifiers and elemental type lists
 * with key-checked invalidation so decode/initialize/SpeciesAdditions mutations never serve stale data.
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = FormData.class, remap = false)
public abstract class FormDataMixin {

  @Shadow private String name;
  @Shadow public Species species;
  @Shadow public abstract ElementalType getPrimaryType();
  @Shadow public abstract ElementalType getSecondaryType();

  @Unique private String formOnlyShowdownIdCache = null;
  @Unique private String cobblemonPatches$cachedFormOnlyName = null;
  @Unique private String showdownIdCache = null;
  @Unique private String cobblemonPatches$cachedShowdownName = null;
  @Unique private Species cobblemonPatches$cachedShowdownSpecies = null;
  @Unique private String cobblemonPatches$cachedSpeciesShowdownId = null;
  @Unique private ElementalType cobblemonPatches$cachedPrimaryType = null;
  @Unique private ElementalType cobblemonPatches$cachedSecondaryType = null;
  @Unique private List<ElementalType> cobblemonPatches$cachedTypes = null;

  /**
   * Returns a cached immutable 1- or 2-element list of the form's elemental types.
   *
   * @return cached elemental types iterable
   * @author CobblemonPatches
   * @reason Avoids allocating ElementalType[2] and CollectionsKt.listOf() on every getTypes() call.
   */
  @Overwrite
  public final Iterable<ElementalType> getTypes() {
    ElementalType primary = this.getPrimaryType();
    ElementalType secondary = this.getSecondaryType();
    if (primary == null) {
      return secondary != null ? List.of(secondary) : List.of();
    }
    List<ElementalType> cached = this.cobblemonPatches$cachedTypes;
    if (cached != null
        && primary == this.cobblemonPatches$cachedPrimaryType
        && secondary == this.cobblemonPatches$cachedSecondaryType) {
      return cached;
    }

    List<ElementalType> resolved = secondary != null ? List.of(primary, secondary) : List.of(primary);
    this.cobblemonPatches$cachedPrimaryType = primary;
    this.cobblemonPatches$cachedSecondaryType = secondary;
    this.cobblemonPatches$cachedTypes = resolved;
    return resolved;
  }

  /**
   * Returns the cached full Showdown identifier if name and parent species ID are unchanged.
   *
   * @param cir callback returnable containing the cached identifier
   */
  @Inject(method = "showdownId", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$headShowdownId(CallbackInfoReturnable<String> cir) {
    if (showdownIdCache != null
        && Objects.equals(this.name, cobblemonPatches$cachedShowdownName)
        && this.species != null
        && this.species == cobblemonPatches$cachedShowdownSpecies
        && Objects.equals(this.species.showdownId(), cobblemonPatches$cachedSpeciesShowdownId)) {
      cir.setReturnValue(showdownIdCache);
    }
  }

  /**
   * Caches and interns the newly computed full Showdown identifier.
   *
   * @param cir callback returnable containing the result
   */
  @Inject(method = "showdownId", at = @At("RETURN"))
  private void cobblemonPatches$returnShowdownId(CallbackInfoReturnable<String> cir) {
    String result = cir.getReturnValue();
    if (result != null && this.species != null) {
      showdownIdCache = result.intern();
      cobblemonPatches$cachedShowdownName = this.name;
      cobblemonPatches$cachedShowdownSpecies = this.species;
      cobblemonPatches$cachedSpeciesShowdownId = this.species.showdownId();
    }
  }

  /**
   * Returns the cached form-only Showdown identifier if {@code name} is unchanged.
   *
   * @param cir callback returnable containing the cached identifier
   */
  @Inject(method = "formOnlyShowdownId", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$headFormOnlyShowdownId(CallbackInfoReturnable<String> cir) {
    if (formOnlyShowdownIdCache != null
        && Objects.equals(this.name, cobblemonPatches$cachedFormOnlyName)) {
      cir.setReturnValue(formOnlyShowdownIdCache);
    }
  }

  /**
   * Caches and interns the newly computed form-only Showdown identifier.
   *
   * @param cir callback returnable containing the result
   */
  @Inject(method = "formOnlyShowdownId", at = @At("RETURN"))
  private void cobblemonPatches$returnFormOnlyShowdownId(CallbackInfoReturnable<String> cir) {
    String result = cir.getReturnValue();
    if (result != null) {
      formOnlyShowdownIdCache = result.intern();
      cobblemonPatches$cachedFormOnlyName = this.name;
    }
  }
}
