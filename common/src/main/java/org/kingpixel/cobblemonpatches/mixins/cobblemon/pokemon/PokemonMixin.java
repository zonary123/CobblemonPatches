package org.kingpixel.cobblemonpatches.mixins.cobblemon.pokemon;

import com.cobblemon.mod.common.api.pokemon.evolution.Evolution;
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.pokemon.activestate.PokemonState;
import com.cobblemon.mod.common.pokemon.requirements.BlocksTraveledRequirement;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link Pokemon} to cache showdown IDs, cache blocks-traveled evolution checks,
 * and guarantee main-thread execution for {@code recall()}.
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = Pokemon.class, remap = false)
public abstract class PokemonMixin {

  @Shadow private boolean isClient;
  @Shadow private FormData form;

  @Unique private String showdownIdCache = null;
  @Unique private FormData cobblemonPatches$blocksTraveledForm = null;
  @Unique private int cobblemonPatches$blocksTraveledEvoCount = -1;
  @Unique private boolean cobblemonPatches$hasBlocksTraveled = false;

  /**
   * Returns the cached showdown identifier if available.
   *
   * @param cir callback returnable
   */
  @Inject(method = "showdownId", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$headShowdownId(CallbackInfoReturnable<String> cir) {
    if (showdownIdCache != null) {
      cir.setReturnValue(showdownIdCache);
    }
  }

  /**
   * Caches and interns the calculated showdown identifier.
   *
   * @param cir callback returnable
   */
  @Inject(method = "showdownId", at = @At("RETURN"))
  private void cobblemonPatches$returnShowdownId(CallbackInfoReturnable<String> cir) {
    if (showdownIdCache == null && cir.getReturnValue() != null) {
      showdownIdCache = cir.getReturnValue().intern();
    }
  }

  /**
   * Invalidates caches when the Pokemon species changes (both before and after callbacks).
   */
  @Inject(method = "setSpecies", at = {@At("HEAD"), @At("RETURN")})
  private void cobblemonPatches$onSetSpecies(Species value, CallbackInfo ci) {
    showdownIdCache = null;
    cobblemonPatches$blocksTraveledForm = null;
    cobblemonPatches$blocksTraveledEvoCount = -1;
  }

  /**
   * Invalidates caches when the Pokemon form changes (both before and after callbacks).
   */
  @Inject(method = "setForm", at = {@At("HEAD"), @At("RETURN")})
  private void cobblemonPatches$onSetForm(FormData value, CallbackInfo ci) {
    showdownIdCache = null;
    cobblemonPatches$blocksTraveledForm = null;
    cobblemonPatches$blocksTraveledEvoCount = -1;
  }

  /**
   * Caches whether the Pokemon's current form has any BlocksTraveledRequirement evolution,
   * eliminating per-tick evolution sorting and ArrayList flatMap/filter allocations in travel().
   *
   * @return true if any evolution requires blocks traveled
   * @author CobblemonPatches
   * @reason Avoids sorting evolutions and allocating two ArrayLists on every movement tick.
   */
  @Overwrite
  public final boolean hasBlocksTraveledRequirement() {
    FormData currentForm = this.form;
    if (currentForm == null) {
      return false;
    }
    Set<Evolution> evolutions = currentForm.getEvolutions();
    int evoCount = evolutions.size();
    if (currentForm == this.cobblemonPatches$blocksTraveledForm
        && evoCount == this.cobblemonPatches$blocksTraveledEvoCount) {
      return this.cobblemonPatches$hasBlocksTraveled;
    }

    boolean found = false;
    outer:
    for (Evolution evolution : evolutions) {
      for (Requirement requirement : evolution.getRequirements()) {
        if (requirement instanceof BlocksTraveledRequirement) {
          found = true;
          break outer;
        }
      }
    }

    this.cobblemonPatches$blocksTraveledForm = currentForm;
    this.cobblemonPatches$blocksTraveledEvoCount = evoCount;
    this.cobblemonPatches$hasBlocksTraveled = found;
    return found;
  }

  /**
   * Ensures server-side Pokemon.recall() executes atomically on the main server thread so state
   * transition to InactivePokemonState and entity discard never split across threads.
   */
  @WrapMethod(method = "recall")
  private void cobblemonPatches$ensureRecallOnMainThread(Operation<Void> original) {
    MinecraftServer server = CobblemonPatches.server;
    if (!this.isClient && server != null && server.isRunning() && !server.isSameThread()) {
      Pokemon self = (Pokemon) (Object) this;
      PokemonState expectedState = self.getState();
      server.execute(() -> {
        if (self.getState() == expectedState) {
          original.call();
        }
      });
      return;
    }
    original.call();
  }
}
