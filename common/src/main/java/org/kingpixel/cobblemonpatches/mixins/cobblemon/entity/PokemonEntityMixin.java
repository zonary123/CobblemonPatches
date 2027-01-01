package org.kingpixel.cobblemonpatches.mixins.cobblemon.entity;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.platform.events.PlatformEvents;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.activestate.ActivePokemonState;
import com.cobblemon.mod.common.pokemon.activestate.InactivePokemonState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.events.common.TickEvent;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;
import kotlin.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.ShoulderRidingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.kingpixel.cobblemonpatches.entity.PokemonEntityUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link PokemonEntity} providing deferred despawn processing on server tick end
 * (preventing ConcurrentModificationException in {@code stopSeenByPlayer}) and anti-duplication
 * guards for orphaned or disconnecting player Pokémon.
 */
@Mixin(PokemonEntity.class)
public abstract class PokemonEntityMixin extends ShoulderRidingEntity {

  @Unique private static final double cobblemonPatches$TRACKING_DISTANCE_SQR = 64.0 * 64.0;
  @Unique private static final ArrayDeque<PokemonEntity> DESPAWN_QUEUE = new ArrayDeque<>();
  @Unique private static final Set<PokemonEntity> cobblemonPatches$PENDING_BATTLE_DISCARD =
      Collections.newSetFromMap(new IdentityHashMap<>());
  @Unique private static int cobblemonPatches$battleCleanupTick = 0;

  @Unique private boolean cobblemonPatches$pendingDiscard = false;

  protected PokemonEntityMixin(EntityType<? extends ShoulderRidingEntity> entityType, Level world) {
    super(entityType, world);
  }

  /**
   * Registers server tick end, player quit, and server stop listeners on the main server thread.
   *
   * @param ci callback info
   */
  @Inject(method = "<clinit>", at = @At("TAIL"))
  private static void registerEndServerTickListener(CallbackInfo ci) {
    CacheLifecycle.registerServerStopHook(() -> {
      DESPAWN_QUEUE.clear();
      cobblemonPatches$PENDING_BATTLE_DISCARD.clear();
      cobblemonPatches$battleCleanupTick = 0;
    });

    PlatformEvents.SERVER_PLAYER_LOGOUT.subscribe(Priority.HIGHEST, event -> {
      if (!CobblemonPatches.getConfig().isPokemonHeldItemDupeFixEnabled()) {
        return Unit.INSTANCE;
      }
      PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(event.getPlayer());
      for (Pokemon pokemon : party) {
        PokemonEntity entity = pokemon.getEntity();
        if (entity != null && !entity.isRemoved() && entity.getTethering() == null) {
          discardAndDeactivate(entity);
        }
      }
      return Unit.INSTANCE;
    });

    TickEvent.SERVER_POST.register(server -> {
      PokemonEntity pokemonEntity;
      while ((pokemonEntity = DESPAWN_QUEUE.poll()) != null) {
        if (pokemonEntity.isRemoved()) {
          continue;
        }
        if (canSafelyDiscard(pokemonEntity)) {
          discardAndDeactivate(pokemonEntity);
        } else if (pokemonEntity.getTethering() == null) {
          ((PokemonEntityMixin) (Object) pokemonEntity).cobblemonPatches$pendingDiscard = false;
          cobblemonPatches$PENDING_BATTLE_DISCARD.add(pokemonEntity);
        } else {
          ((PokemonEntityMixin) (Object) pokemonEntity).cobblemonPatches$pendingDiscard = false;
        }
      }

      if (!cobblemonPatches$PENDING_BATTLE_DISCARD.isEmpty() && (++cobblemonPatches$battleCleanupTick % 20 == 0)) {
        Iterator<PokemonEntity> iterator = cobblemonPatches$PENDING_BATTLE_DISCARD.iterator();
        while (iterator.hasNext()) {
          PokemonEntity pending = iterator.next();
          if (pending == null || pending.isRemoved()) {
            iterator.remove();
            continue;
          }
          if (PokemonEntityUtils.isOrphanedPlayerPokemon(pending)) {
            iterator.remove();
            discardAndDeactivate(pending);
            continue;
          }
          if (pending.getBattleId() == null && !pending.isBattling()) {
            iterator.remove();
            LivingEntity owner = pending.getOwner();
            if (owner == null
                || owner.level() != pending.level()
                || pending.distanceToSqr(owner) > cobblemonPatches$TRACKING_DISTANCE_SQR) {
              discardAndDeactivate(pending);
            } else {
              ((PokemonEntityMixin) (Object) pending).cobblemonPatches$pendingDiscard = false;
            }
          }
        }
      }
    });
  }

  /**
   * Determines whether a Pokémon entity can safely be discarded from the world.
   */
  @Unique
  private static boolean canSafelyDiscard(PokemonEntity entity) {
    if (entity == null || entity.isRemoved()) {
      return false;
    }
    if (PokemonEntityUtils.isOrphanedPlayerPokemon(entity)) {
      return true;
    }
    return entity.getBattleId() == null && !entity.isBattling();
  }

  /**
   * Safely discards a Pokémon entity, cleanly terminating any linked battle and resetting
   * its Pokémon data state back to inactive only if that state still points to this exact entity.
   */
  @Unique
  private static void discardAndDeactivate(PokemonEntity entity) {
    if (entity.getBattleId() != null) {
      PokemonBattle battle = BattleRegistry.getBattle(entity.getBattleId());
      if (battle != null && !battle.getEnded()) {
        battle.stop();
      }
    }
    if (!entity.isRemoved()) {
      entity.discard();
    }
    Pokemon poke = entity.getPokemon();
    if (poke != null
        && poke.getState() instanceof ActivePokemonState activeState
        && activeState.getEntity() == entity) {
      poke.setState(new InactivePokemonState());
    }
  }

  /**
   * Periodically validates that player-owned party Pokemon entities do not linger in the world
   * if their owner player disconnected, switched servers, or reloaded a newer party store instance.
   */
  @Inject(method = "tick", at = @At("HEAD"))
  private void guardOrphanedPokemon(CallbackInfo ci) {
    if (this.level().isClientSide() || this.isRemoved() || this.tickCount % 20 != 0) {
      return;
    }

    PokemonEntity self = (PokemonEntity) (Object) this;
    if (PokemonEntityUtils.isOrphanedPlayerPokemon(self)) {
      discardAndDeactivate(self);
    }
  }

  /**
   * Blocks held/cosmetic item extraction or swaps on any orphaned, stale-store, or pending-discard
   * PokemonEntity before the interaction can return a duplicate ItemStack to a player.
   */
  @Inject(method = "offerItem", at = @At("HEAD"), cancellable = true, remap = false)
  private void cobblemonPatches$guardOfferItem(
      Player player,
      ItemStack stack,
      boolean isCosmetic,
      CallbackInfoReturnable<Boolean> cir
  ) {
    if (this.level().isClientSide() || !CobblemonPatches.getConfig().isPokemonHeldItemDupeFixEnabled()) {
      return;
    }
    PokemonEntity self = (PokemonEntity) (Object) this;
    if (this.cobblemonPatches$pendingDiscard || PokemonEntityUtils.isOrphanedPlayerPokemon(self)) {
      discardAndDeactivate(self);
      cir.setReturnValue(false);
    }
  }

  /**
   * Defers entity removal by queuing the entity to be discarded at the end of the server world tick.
   *
   * @author MemencioPerez
   * @reason Avoids ConcurrentModificationException during Entity#remove inside stopSeenByPlayer.
   */
  @WrapOperation(
      method = "stopSeenByPlayer",
      at = @At(
          value = "INVOKE",
          target = "Lcom/cobblemon/mod/common/entity/pokemon/PokemonEntity;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"
      )
  )
  public void cobblemonpatches$doNotCallEntityRemove(
      PokemonEntity pokemonEntity,
      RemovalReason reason,
      Operation<Void> original
  ) {
    if (this.isRemoved()) {
      return;
    }
    if (canSafelyDiscard(pokemonEntity)) {
      this.cobblemonPatches$pendingDiscard = true;
    }
    DESPAWN_QUEUE.add(pokemonEntity);
  }
}
