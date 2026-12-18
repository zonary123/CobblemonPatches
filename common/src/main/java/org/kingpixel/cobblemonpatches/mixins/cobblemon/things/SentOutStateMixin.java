package org.kingpixel.cobblemonpatches.mixins.cobblemon.things;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.activestate.SentOutState;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.MinecraftServer;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fallback main-thread guard for direct off-thread {@link SentOutState#recall()} invocations.
 * Standard {@code Pokemon.recall()} calls are marshaled atomically at {@code PokemonMixin} so state
 * transition and entity discard execute together on the main server thread.
 */
@Mixin(value = SentOutState.class, remap = false)
public abstract class SentOutStateMixin {

  @WrapMethod(method = "recall")
  private void ensureMain(Operation<Void> original) {
    MinecraftServer server = CobblemonPatches.server;
    if (server != null && server.isRunning() && !server.isSameThread()) {
      SentOutState self = (SentOutState) (Object) this;
      PokemonEntity expectedEntity = self.getEntity();
      server.execute(() -> {
        if (self.getEntity() == expectedEntity) {
          original.call();
        }
      });
      return;
    }

    original.call();
  }
}
