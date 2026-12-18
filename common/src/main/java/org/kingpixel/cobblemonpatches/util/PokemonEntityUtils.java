package org.kingpixel.cobblemonpatches.util;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.storage.PokemonStore;
import com.cobblemon.mod.common.api.storage.StoreCoordinates;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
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
          return liveParty != partyStore;
        }
      }
    }

    return false;
  }
}
