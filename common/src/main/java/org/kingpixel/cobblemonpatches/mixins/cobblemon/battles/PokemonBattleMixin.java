package org.kingpixel.cobblemonpatches.mixins.cobblemon.battles;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.battles.model.actor.EntityBackedBattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFledEvent;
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
import kotlin.Unit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.config.ModConfig;
import org.kingpixel.cobblemonpatches.util.TextUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

import static com.cobblemon.mod.common.util.LocalizationUtilsKt.battleLang;

/**
 * Hardens {@link PokemonBattle} with re-entrant stop protection, safe Showdown action dispatch,
 * disconnected-player entity cleanup, wild entity removal detection, and configurable inactivity timeout.
 *
 * @author Carlos Varas Alonso
 */
@Mixin(value = PokemonBattle.class, remap = false)
public abstract class PokemonBattleMixin {

  @Unique
  private int inactivityTicks = 0;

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

  /**
   * Watchdog on battle ticking to detect removed wild entities and check inactivity timeout.
   *
   * @param ci callback info
   */
  @Inject(method = "tick", at = @At("TAIL"))
  private void watchdogTick(CallbackInfo ci) {
    PokemonBattle self = (PokemonBattle) (Object) this;
    if (!self.getStarted() || self.getEnded()) {
      this.inactivityTicks = 0;
      return;
    }

    if (checkWildEntitiesRemoved(self)) {
      Cobblemon.LOGGER.warn("Wild Pokémon entity removed from world during battle {}. Ending battle safely.", self.getBattleId());
      PlayerBattleActor playerActor = findAnyPlayer(self.getActors());
      postBattleFledEvent(self, playerActor);
      sendFleeMessages(self.getActors());
      self.setFled(true);
      self.stop();
      return;
    }

    checkInactivityTimeout(self);
  }

  @Unique
  private boolean checkWildEntitiesRemoved(PokemonBattle self) {
    if (!self.isPvW()
        || self.getEnded()
        || !self.getDispatches().isEmpty()
        || !self.getCaptureActions().isEmpty()
        || isWildDefeated(self)) {
      return false;
    }

    boolean foundWildActor = false;
    for (BattleActor actor : self.getActors()) {
      if (actor.getType() != ActorType.WILD) {
        continue;
      }
      foundWildActor = true;
      if (hasPresentWildPokemon(actor)) {
        return false;
      }
    }
    return foundWildActor;
  }

  @Unique
  private boolean hasPresentWildPokemon(BattleActor actor) {
    if (actor instanceof EntityBackedBattleActor<?> entityActor) {
      Entity entity = entityActor.getEntity();
      if (entity != null && !entity.isRemoved()) {
        return true;
      }
    }

    for (BattlePokemon battlePokemon : actor.getPokemonList()) {
      if (battlePokemon.getHealth() <= 0 || battlePokemon.getGone()) {
        continue;
      }
      Pokemon effected = battlePokemon.getEffectedPokemon();
      if (effected.getOwnerPlayer() != null) {
        return true;
      }
      PokemonEntity entity = battlePokemon.getEntity();
      if (entity != null && !entity.isRemoved()) {
        return true;
      }
    }
    return false;
  }

  @Unique
  private boolean hasAlivePokemon(BattleActor actor) {
    for (BattlePokemon pokemon : actor.getPokemonList()) {
      if (pokemon.getHealth() > 0 && !pokemon.getGone()) {
        return true;
      }
    }
    return false;
  }

  @Unique
  private boolean isWildDefeated(PokemonBattle self) {
    boolean hasWildActor = false;
    for (BattleActor actor : self.getActors()) {
      if (actor.getType() == ActorType.WILD) {
        hasWildActor = true;
        if (hasAlivePokemon(actor)) {
          return false;
        }
      }
    }
    return hasWildActor;
  }

  @Unique
  private void checkInactivityTimeout(PokemonBattle self) {
    ModConfig config = CobblemonPatches.getConfig();
    int timeoutSeconds = config.getBattleInactivityTimeoutSeconds();
    if (timeoutSeconds <= 0) {
      this.inactivityTicks = 0;
      return;
    }

    if (!self.getDispatches().isEmpty() || !self.getCaptureActions().isEmpty()) {
      this.inactivityTicks = 0;
      return;
    }

    boolean waitingForInput = false;
    for (BattleActor actor : self.getActors()) {
      if (actor.getMustChoose()) {
        waitingForInput = true;
        break;
      }
    }

    if (waitingForInput) {
      this.inactivityTicks++;
      long maxTicks = timeoutSeconds * 20L;
      if (this.inactivityTicks > maxTicks) {
        Cobblemon.LOGGER.warn("Battle {} timed out after {}s of total inactivity/lock. Resolving to prevent freeze.", self.getBattleId(), timeoutSeconds);
        Component timeoutMsg = TextUtils.parse(config.getBattleInactivityTimeoutMessage());
        self.broadcastChatMessage(timeoutMsg);
        self.stop();
        this.inactivityTicks = 0;
      }
    } else {
      this.inactivityTicks = 0;
    }
  }

  /**
   * Finds any player battle actor present among the given actors.
   *
   * @param allActors iterable of battle actors
   * @return player battle actor or null
   */
  @Unique
  private PlayerBattleActor findAnyPlayer(Iterable<BattleActor> allActors) {
    for (BattleActor actor : allActors) {
      if (actor instanceof PlayerBattleActor player) return player;
    }
    return null;
  }

  /**
   * Posts the {@link BattleFledEvent} on the Cobblemon event bus.
   *
   * @param battle the fled battle instance
   * @param player the player battle actor
   */
  @Unique
  private void postBattleFledEvent(PokemonBattle battle, PlayerBattleActor player) {
    if (player != null) {
      BattleFledEvent[] events = {new BattleFledEvent(battle, player)};
      CobblemonEvents.BATTLE_FLED.post(events, e -> Unit.INSTANCE);
    }
  }

  /**
   * Sends the flee localization message to all participating actors.
   *
   * @param allActors iterable of battle actors
   */
  @Unique
  private void sendFleeMessages(Iterable<BattleActor> allActors) {
    Component text = battleLang("flee")
      .setStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW));
    for (BattleActor actor : allActors) {
      if (actor instanceof EntityBackedBattleActor<?> entityActor) {
        Entity entity = entityActor.getEntity();
        if (entity != null && !entity.isRemoved()) {
          entity.sendSystemMessage(text);
        }
      }
    }
  }
}
