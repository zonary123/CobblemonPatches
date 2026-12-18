package org.kingpixel.cobblemonpatches.mixins.cobblemon.storage;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.storage.PokemonStore;
import com.cobblemon.mod.common.api.storage.factory.FileBackedPokemonStoreFactory;
import com.cobblemon.mod.common.platform.events.ServerTickEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import kotlin.Unit;
import net.minecraft.core.RegistryAccess;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin into {@link FileBackedPokemonStoreFactory} implementing tick-spread autosave routines
 * for dirty Pokémon stores while preserving per-player cross-store atomicity (Party + PC saved in
 * the same tick) and never silently dropping dirty flags on transient save failures.
 */
@Mixin(value = FileBackedPokemonStoreFactory.class, remap = false)
public abstract class FileBackedPokemonStoreFactoryMixin {

  @Shadow private Set<PokemonStore<?>> dirtyStores;
  @Shadow private int passedTicks;

  @Shadow public abstract void save(PokemonStore<?> store, RegistryAccess registryAccess);

  @Unique private final ArrayDeque<PokemonStore<?>> cobblemonPatches$pendingBatch = new ArrayDeque<>();

  /**
   * Spreads dirty Pokemon store saving incrementally across game ticks on the main server thread.
   *
   * @author Zonary123
   * @reason Implements tick-spreading autosave without breaking per-player Party/PC atomicity or
   *         clearing dirty flags when save() throws a transient exception.
   */
  @Inject(method = "saveSubscription$lambda$0", at = @At("HEAD"), cancellable = true)
  private static void cobblemonpatches$tickSpreadingAutosave(
      FileBackedPokemonStoreFactory<?> factory,
      ServerTickEvent.Pre it,
      CallbackInfoReturnable<Unit> cir
  ) {
    FileBackedPokemonStoreFactoryMixin self = (FileBackedPokemonStoreFactoryMixin) (Object) factory;
    int saveIntervalSeconds = Cobblemon.INSTANCE.getConfig().getPokemonSaveIntervalSeconds();
    if (saveIntervalSeconds <= 0) {
      cir.setReturnValue(Unit.INSTANCE);
      return;
    }

    self.passedTicks++;
    int targetTicks = 20 * saveIntervalSeconds;

    if (self.passedTicks >= targetTicks && self.cobblemonPatches$pendingBatch.isEmpty()) {
      if (!self.dirtyStores.isEmpty()) {
        self.cobblemonPatches$pendingBatch.addAll(self.dirtyStores);
      }
      self.passedTicks = 0;
    }

    if (!self.cobblemonPatches$pendingBatch.isEmpty()) {
      RegistryAccess registryManager = it.getServer().registryAccess();
      int maxSaves = Math.max(1, CobblemonPatches.getConfig().getAutosaveStoresPerTick());
      int attemptedThisTick = 0;
      Set<PokemonStore<?>> attemptedStores = Collections.newSetFromMap(new IdentityHashMap<>());

      while (attemptedThisTick < maxSaves && !self.cobblemonPatches$pendingBatch.isEmpty()) {
        PokemonStore<?> store = self.cobblemonPatches$pendingBatch.poll();
        if (store == null || !self.dirtyStores.contains(store) || attemptedStores.contains(store)) {
          continue;
        }

        UUID ownerUuid = store.getUuid();
        List<PokemonStore<?>> playerStores = cobblemonPatches$collectDirtyStoresForUuid(self.dirtyStores, ownerUuid);
        for (int i = 0; i < playerStores.size(); i++) {
          PokemonStore<?> target = playerStores.get(i);
          if (!self.dirtyStores.contains(target) || !attemptedStores.add(target)) {
            continue;
          }
          if (CobblemonPatches.getConfig().isDebug()) {
            CobblemonPatches.LOGGER.info(
                "Autosaving dirty PokemonStore {} (remaining batch: {})",
                target.getUuid(),
                self.cobblemonPatches$pendingBatch.size()
            );
          }
          attemptedThisTick++;
          try {
            self.save(target, registryManager);
          } catch (Exception e) {
            CobblemonPatches.LOGGER.error(
                "Failed to autosave PokemonStore {} — keeping dirty flag for retry/logout save",
                target.getUuid(),
                e
            );
          }
        }
      }
    }

    cir.setReturnValue(Unit.INSTANCE);
  }

  @Unique
  private static List<PokemonStore<?>> cobblemonPatches$collectDirtyStoresForUuid(
      Set<PokemonStore<?>> dirtyStores,
      UUID uuid
  ) {
    List<PokemonStore<?>> matching = new ArrayList<>(2);
    for (PokemonStore<?> candidate : dirtyStores) {
      if (uuid.equals(candidate.getUuid())) {
        matching.add(candidate);
      }
    }
    return matching;
  }
}
