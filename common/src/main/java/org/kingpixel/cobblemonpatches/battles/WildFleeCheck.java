package org.kingpixel.cobblemonpatches.battles;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.battles.model.actor.EntityBackedBattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFledEvent;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import kotlin.Unit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;

import static com.cobblemon.mod.common.util.LocalizationUtilsKt.battleLang;

public final class WildFleeCheck {
  private WildFleeCheck() {
  }

  public static boolean shouldCheck(PokemonBattle battle) {
    // getActors() allocates a combined list, so inspect the side arrays directly on tick.
    return battle.getCaptureActions().isEmpty()
        && (hasActiveWildPokemon(battle.getSide1().getActors()) || hasActiveWildPokemon(battle.getSide2().getActors()));
  }

  public static void endIfWildEntitiesMissing(PokemonBattle battle) {
    if (!battle.getStarted() || battle.getEnded() || !battle.isPvW() || !battle.getDispatches().isEmpty()) {
      return;
    }
    if (!shouldCheck(battle)
        || hasPresentWildPokemon(battle.getSide1().getActors())
        || hasPresentWildPokemon(battle.getSide2().getActors())) {
      return;
    }

    Cobblemon.LOGGER.warn("Wild Pokémon entity removed from world during battle {}. Ending battle safely.", battle.getBattleId());
    postBattleFledEvent(battle);
    sendFleeMessages(battle.getActors());
    battle.setFled(true);
    battle.stop();
  }

  private static boolean hasActiveWildPokemon(BattleActor[] actors) {
    for (BattleActor actor : actors) {
      if (actor.getType() != ActorType.WILD) {
        continue;
      }
      for (BattlePokemon pokemon : actor.getPokemonList()) {
        if (isActive(pokemon)) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean isActive(BattlePokemon pokemon) {
    return pokemon.getHealth() > 0 && !pokemon.getGone();
  }

  private static boolean hasPresentWildPokemon(BattleActor[] actors) {
    for (BattleActor actor : actors) {
      if (actor.getType() != ActorType.WILD) {
        continue;
      }
      if (actor instanceof EntityBackedBattleActor<?> entityActor && isPresent(entityActor.getEntity())) {
        return true;
      }
      for (BattlePokemon pokemon : actor.getPokemonList()) {
        if (isActive(pokemon) && (pokemon.getEffectedPokemon().getOwnerPlayer() != null || isPresent(pokemon.getEntity()))) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean isPresent(Entity entity) {
    return entity != null && !entity.isRemoved();
  }

  private static void postBattleFledEvent(PokemonBattle battle) {
    for (BattleActor actor : battle.getActors()) {
      if (actor instanceof PlayerBattleActor player) {
        BattleFledEvent[] events = {new BattleFledEvent(battle, player)};
        CobblemonEvents.BATTLE_FLED.post(events, e -> Unit.INSTANCE);
        return;
      }
    }
  }

  private static void sendFleeMessages(Iterable<BattleActor> actors) {
    Component text = battleLang("flee").setStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW));
    for (BattleActor actor : actors) {
      if (actor instanceof EntityBackedBattleActor<?> entityActor) {
        Entity entity = entityActor.getEntity();
        if (isPresent(entity)) {
          entity.sendSystemMessage(text);
        }
      }
    }
  }
}
