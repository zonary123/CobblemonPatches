package org.kingpixel.cobblemonpatches.mixins.cobblemon.network;

import com.cobblemon.mod.common.api.net.NetworkPacket;
import com.cobblemon.mod.common.net.messages.client.trade.TradeCancelledPacket;
import com.cobblemon.mod.common.net.messages.server.trade.CancelTradePacket;
import com.cobblemon.mod.common.net.serverhandling.trade.UpdateTradeOfferHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(UpdateTradeOfferHandler.class)
public abstract class UpdateTradeOfferHandlerMixin {
  // A stale offer needs a cancellation notice, not the serverbound cancel request.
  @ModifyArg(
    method = "handle(Lcom/cobblemon/mod/common/net/messages/server/trade/UpdateTradeOfferPacket;"
      + "Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerPlayer;)V",
    at = @At(
      value = "INVOKE",
      target = "Lcom/cobblemon/mod/common/CobblemonNetwork;sendPacket("
        + "Lnet/minecraft/server/level/ServerPlayer;Lcom/cobblemon/mod/common/api/net/NetworkPacket;)V"
    ),
    index = 1
  )
  private NetworkPacket<?> cobblemonPatches$clientboundCancellation(NetworkPacket<?> packet) {
    return packet instanceof CancelTradePacket ? new TradeCancelledPacket() : packet;
  }
}
