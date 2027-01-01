package org.kingpixel.cobblemonpatches.mixins.async;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import org.kingpixel.cobblemonpatches.core.PatchesUtil;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Mixin targeting {@code net.minecraft.server.level.ServerLevel$EntityCallbacks}
 * to guarantee that entity tracking start and stop callbacks run on the main server thread,
 * preventing race conditions or re-adding already-removed entities after deferred execution.
 */
@Mixin(
    targets = {"net.minecraft.server.level.ServerLevel$EntityCallbacks"}
)
public abstract class EntityCallBackMixin {

  @WrapMethod(
      method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V"
  )
  private void guardOnTrackingStart(Entity entity, Operation<?> original) {
    PatchesUtil.catchOp("entity register");

    if (entity == null) {
      original.call((Object) null);
      return;
    }

    MinecraftServer server = entity.getServer();
    if (server != null && server.isRunning() && !server.isSameThread()) {
      server.execute(() -> {
        if (!entity.isRemoved()) {
          original.call(entity);
        }
      });
    } else {
      original.call(entity);
    }
  }

  @WrapMethod(
      method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V"
  )
  private void guardOnTrackingEnd(Entity entity, Operation<?> original) {
    PatchesUtil.catchOp("entity unregister");

    if (entity == null) {
      original.call((Object) null);
      return;
    }

    MinecraftServer server = entity.getServer();
    if (server != null && server.isRunning() && !server.isSameThread()) {
      server.execute(() -> {
        if (server.isRunning()) {
          original.call(entity);
        }
      });
    } else {
      original.call(entity);
    }
  }
}
