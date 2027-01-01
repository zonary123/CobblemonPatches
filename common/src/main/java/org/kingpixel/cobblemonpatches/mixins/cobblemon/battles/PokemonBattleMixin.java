package org.kingpixel.cobblemonpatches.mixins.cobblemon.battles;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.battles.runner.ShowdownService;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.activestate.ActivePokemonState;
import com.cobblemon.mod.common.pokemon.activestate.InactivePokemonState;
import com.cobblemon.mod.common.pokemon.activestate.SentOutState;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerPlayer;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.battles.WildFleeCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Hardens {@link PokemonBattle} with re-entrant stop protection, safe Showdown action dispatch,
 * disconnected-player entity cleanup, and wild entity removal detection.
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = PokemonBattle.class, remap = false)
public abstract class PokemonBattleMixin {

  @Unique
  private boolean stopping = false;

  /**
   * Guards {@link PokemonBattle#stop()} against duplicate or re-entrant stop calls on already ended battles,
   * always clearing {@code stopping} in a {@code finally} block even if a listener throws.
   */
  @WrapMethod(method = "stop")
  private void cobblemonPatches$guardStop(Operation<Void> original) {
    PokemonBattle self = (PokemonBattle) (Object) this;
    if (self.getEnded() || this.stopping) {
      return;
    }
    this.stopping = true;
    try {
      original.call();
    } finally {
      this.stopping = false;
    }
  }

  /**
   * Safely wraps Showdown message dispatch so that a missing or already-closed JS battle stream
   * (GraalJS {@code TypeError: Cannot read property 'write' of undefined}) does not crash the server tick loop
   * and still allows {@link PokemonBattle#end()} to clean up the battle state.
   */
  @WrapOperation(
    method = "writeShowdownAction",
    at = @At(
      value = "INVOKE",
      target = "Lcom/cobblemon/mod/common/battles/runner/ShowdownService;send(Ljava/util/UUID;[Ljava/lang/String;)V"
    )
  )
  private void cobblemonPatches$safeWriteShowdownAction(
    ShowdownService service,
    UUID battleId,
    String[] messages,
    Operation<Void> original
  ) {
    PokemonBattle self = (PokemonBattle) (Object) this;
    if (self.getEnded()) {
      return;
    }

    try {
      original.call(service, battleId, messages);
    } catch (Exception e) {
      Cobblemon.LOGGER.warn(
        "Failed to send Showdown action for battle {} (battle stream missing or already closed): {}",
        battleId,
        e.getMessage()
      );
      if (!this.stopping && !self.getEnded()) {
        self.end();
      }
    }
  }

  /**
   * Safely discards and deactivates all battle Pokemon belonging to disconnected players upon battle termination.
   *
   * @param ci callback info
   */
  @Inject(method = "end", at = @At("TAIL"))
  private void cleanupDisconnectedPlayerEntities(CallbackInfo ci) {
    PokemonBattle self = (PokemonBattle) (Object) this;
    for (BattleActor actor : self.getActors()) {
      if (actor instanceof PlayerBattleActor playerActor && isPlayerOffline(playerActor)) {
        for (BattlePokemon battlePokemon : playerActor.getPokemonList()) {
          discardAndDeactivateBattlePokemon(battlePokemon);
        }
      }
    }
  }

  @Unique
  private boolean isPlayerOffline(PlayerBattleActor playerActor) {
    ServerPlayer player = playerActor.getEntity();
    if (player == null || player.hasDisconnected() || player.isRemoved()) {
      return true;
    }
    return CobblemonPatches.server != null
      && CobblemonPatches.server.getPlayerList().getPlayer(playerActor.getUuid()) == null;
  }

  @Unique
  private void discardAndDeactivateBattlePokemon(BattlePokemon battlePokemon) {
    if (battlePokemon == null) return;

    PokemonEntity directEntity = battlePokemon.getEntity();
    if (directEntity != null && !directEntity.isRemoved()) {
      directEntity.discard();
    }

    safelyDiscardPokemon(battlePokemon.getEffectedPokemon());
    if (battlePokemon.getOriginalPokemon() != battlePokemon.getEffectedPokemon()) {
      safelyDiscardPokemon(battlePokemon.getOriginalPokemon());
    }
  }

  @Unique
  private void safelyDiscardPokemon(Pokemon pokemon) {
    if (pokemon == null) return;
    if (pokemon.getState() instanceof SentOutState sentOutState) {
      PokemonEntity entity = sentOutState.getEntity();
      if (entity != null && !entity.isRemoved()) {
        entity.discard();
      }
      pokemon.setState(new InactivePokemonState());
    } else if (pokemon.getState() instanceof ActivePokemonState activeState) {
      PokemonEntity entity = activeState.getEntity();
      if (entity != null && !entity.isRemoved()) {
        entity.discard();
        pokemon.setState(new InactivePokemonState());
      }
    }
  }

  // The native check treats missing wild positions as a flee, even during capture or victory.
  @WrapWithCondition(
    method = "tick",
    at = @At(value = "INVOKE", target = "Lcom/cobblemon/mod/common/api/battles/model/PokemonBattle;checkFlee()V")
  )
  private boolean cobblemonPatches$guardWildFlee(PokemonBattle battle) {
    return WildFleeCheck.shouldCheck(battle);
  }

  @Inject(method = "tick", at = @At("TAIL"))
  private void cobblemonPatches$checkMissingWildEntities(CallbackInfo ci) {
    WildFleeCheck.endIfWildEntitiesMissing((PokemonBattle) (Object) this);
  }
}
