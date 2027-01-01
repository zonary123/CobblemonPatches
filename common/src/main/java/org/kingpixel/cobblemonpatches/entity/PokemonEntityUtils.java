package org.kingpixel.cobblemonpatches.entity;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.storage.PokemonStore;
import com.cobblemon.mod.common.api.storage.StoreCoordinates;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.kingpixel.cobblemonpatches.CobblemonPatches;

/**
 * Utility methods for Pokémon entity lifecycle, ownership validation, and state evaluation.
 *
 * @author Carlos Varas Alonso
 */
public final class PokemonEntityUtils {

  private PokemonEntityUtils() {
  }

  /**
   * Evaluates whether a Pokémon entity is an orphaned player-owned Pokémon whose owner
   * has disconnected, switched servers, is removed, or whose backing {@link PlayerPartyStore}
   * has been evicted and replaced by a newer loaded store instance.
   * <p>
   * Temporary cloned {@link PlayerPartyStore} instances created by active level-adjusted battles
   * (e.g. level 50 or level 100 battles) are explicitly recognized as valid and not orphaned.
   *
   * @param entity the Pokémon entity to check
   * @return {@code true} if the entity belongs to an offline player or evicted store; {@code false} otherwise
   */
  public static boolean isOrphanedPlayerPokemon(PokemonEntity entity) {
    if (entity == null || entity.isRemoved() || entity.getTethering() != null) {
      return false;
    }

    Pokemon pokemon = entity.getPokemon();
    if (pokemon == null || !pokemon.isPlayerOwned()) {
      return false;
    }

    UUID ownerUuid = entity.getOwnerUUID();
    if (ownerUuid == null) {
      return false;
    }

    MinecraftServer server = CobblemonPatches.server != null ? CobblemonPatches.server : entity.getServer();
    if (server == null || !server.isRunning()) {
      return false;
    }

    ServerPlayer player = server.getPlayerList().getPlayer(ownerUuid);
    if (player == null || player.hasDisconnected()) {
      return true;
    }

    if (CobblemonPatches.getConfig().isPokemonHeldItemDupeFixEnabled()) {
      StoreCoordinates<?> coords = pokemon.getStoreCoordinates().get();
      if (coords != null) {
        PokemonStore<?> store = coords.getStore();
        if (store instanceof PlayerPartyStore partyStore && ownerUuid.equals(partyStore.getUuid())) {
          PlayerPartyStore liveParty = Cobblemon.INSTANCE.getStorage().getParty(player);
          if (liveParty != partyStore) {
            return !isActiveBattleClone(entity, pokemon, player, partyStore);
          }
        }
      }
    }

    return false;
  }

  private static boolean isActiveBattleClone(
      PokemonEntity entity,
      Pokemon pokemon,
      ServerPlayer player,
      PlayerPartyStore partyStore
  ) {
    UUID battleId = entity.getBattleId();
    if (battleId != null) {
      PokemonBattle battle = BattleRegistry.getBattle(battleId);
      if (isBattleUsingClone(battle, entity, pokemon, player, partyStore)) {
        return true;
      }
    }

    PokemonBattle playerBattle = BattleRegistry.getBattleByParticipatingPlayer(player);
    return playerBattle != null && isBattleUsingClone(playerBattle, entity, pokemon, player, partyStore);
  }

  private static boolean isBattleUsingClone(
      PokemonBattle battle,
      PokemonEntity entity,
      Pokemon pokemon,
      ServerPlayer player,
      PlayerPartyStore partyStore
  ) {
    if (battle == null || battle.getEnded()) {
      return false;
    }

    List<PlayerPartyStore> battlePartyStores = battle.getBattlePartyStores();
    for (int i = 0, size = battlePartyStores.size(); i < size; i++) {
      if (battlePartyStores.get(i) == partyStore) {
        return true;
      }
    }

    if (!battle.getPlayers().contains(player)) {
      return false;
    }

    for (BattleActor actor : battle.getActors()) {
      for (BattlePokemon battlePokemon : actor.getPokemonList()) {
        if (battlePokemon.getEffectedPokemon() == pokemon || battlePokemon.getEntity() == entity) {
          return true;
        }
      }
    }
    return false;
  }
}
