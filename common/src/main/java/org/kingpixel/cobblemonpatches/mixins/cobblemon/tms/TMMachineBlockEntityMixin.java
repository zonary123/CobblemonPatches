package org.kingpixel.cobblemonpatches.mixins.cobblemon.tms;

import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.tms.TechnicalMachine;
import com.cobblemon.mod.common.api.tms.TechnicalMachines;
import com.cobblemon.mod.common.block.entity.TMMachineBlockEntity;
import com.cobblemon.mod.common.block.tmmachine.TMMachineMenu;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.util.TMCraftEventBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Patches {@link TMMachineBlockEntity} to emit TM crafting events to CobbleUtils
 * (when installed) and allows disabling the hook via {@code enableTMCraftEventPatch}
 * in {@code cobblemonpatches.json}.
 */
@Mixin(value = TMMachineBlockEntity.class, remap = false)
public abstract class TMMachineBlockEntityMixin extends BlockEntity {

  @Unique
  private static final double cobblemonPatches$MAX_CREDIT_DISTANCE_SQR = 12.0 * 12.0;

  @Unique
  private static final long cobblemonPatches$INTERACTION_TIMEOUT_TICKS = 20L * 60L;

  protected TMMachineBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
    super(type, pos, state);
  }

  @Shadow
  public abstract String getActiveMove();

  @Unique
  private UUID cobblemonPatches$lastPlayerUuid;

  @Unique
  private long cobblemonPatches$lastInteractionTick = Long.MIN_VALUE;

  @Inject(method = "createMenu", at = @At("HEAD"), remap = true)
  private void cobblemonPatches$onCreateMenu(
      int syncId,
      Inventory playerInventory,
      CallbackInfoReturnable<AbstractContainerMenu> cir
  ) {
    if (playerInventory.player instanceof ServerPlayer serverPlayer) {
      this.cobblemonPatches$lastPlayerUuid = serverPlayer.getUUID();
      if (this.level != null) {
        this.cobblemonPatches$lastInteractionTick = this.level.getGameTime();
      }
    }
  }

  @Inject(
      method = "craftTM",
      at = @At(
          value = "INVOKE",
          target = "Lcom/cobblemon/mod/common/block/entity/TMMachineBlockEntity;playSound"
      ),
      remap = false
  )
  private void cobblemonPatches$onCraftTM(CallbackInfo ci) {
    try {
      if (!CobblemonPatches.getConfig().isEnableTMCraftEventPatch()) {
        return;
      }
      if (!TMCraftEventBridge.isAvailable()) {
        return;
      }
      if (this.level == null || this.level.isClientSide()) {
        return;
      }

      String activeMove = getActiveMove();
      if (activeMove == null || activeMove.isEmpty()) {
        return;
      }

      MoveTemplate move = Moves.getByName(activeMove);
      if (move == null) {
        return;
      }

      TechnicalMachine tm = TechnicalMachines.INSTANCE.getMoveToTM().get(move);
      if (tm == null) {
        return;
      }

      ItemStack craftedStack = tm.createItemStack();
      TMMachineBlockEntity tmMachine = (TMMachineBlockEntity) (Object) this;
      ServerPlayer player = this.level instanceof ServerLevel serverLevel
          ? cobblemonPatches$resolveCrafter(serverLevel, tmMachine)
          : null;

      TMCraftEventBridge.emit(player, craftedStack, move, tm, tmMachine, this.level, this.worldPosition);
    } catch (Exception e) {
      CobblemonPatches.LOGGER.error("Error in TMMachineBlockEntityMixin#cobblemonPatches$onCraftTM", e);
    }
  }

  @Unique
  private ServerPlayer cobblemonPatches$resolveCrafter(ServerLevel serverLevel, TMMachineBlockEntity tmMachine) {
    double centerX = this.worldPosition.getX() + 0.5;
    double centerY = this.worldPosition.getY() + 0.5;
    double centerZ = this.worldPosition.getZ() + 0.5;

    ServerPlayer lastPlayer = null;
    if (this.cobblemonPatches$lastPlayerUuid != null) {
      lastPlayer = serverLevel.getServer().getPlayerList().getPlayer(this.cobblemonPatches$lastPlayerUuid);
      if (lastPlayer != null && !lastPlayer.hasDisconnected() && lastPlayer.level() == serverLevel) {
        if (cobblemonPatches$isViewingThisMachine(lastPlayer, tmMachine)) {
          this.cobblemonPatches$lastInteractionTick = serverLevel.getGameTime();
          return lastPlayer;
        }
      } else {
        lastPlayer = null;
        this.cobblemonPatches$lastPlayerUuid = null;
      }
    }

    for (ServerPlayer player : serverLevel.players()) {
      if (!player.hasDisconnected() && cobblemonPatches$isViewingThisMachine(player, tmMachine)) {
        this.cobblemonPatches$lastPlayerUuid = player.getUUID();
        this.cobblemonPatches$lastInteractionTick = serverLevel.getGameTime();
        return player;
      }
    }

    if (lastPlayer != null
        && this.cobblemonPatches$lastInteractionTick != Long.MIN_VALUE
        && (serverLevel.getGameTime() - this.cobblemonPatches$lastInteractionTick)
            <= cobblemonPatches$INTERACTION_TIMEOUT_TICKS
        && lastPlayer.distanceToSqr(centerX, centerY, centerZ) <= cobblemonPatches$MAX_CREDIT_DISTANCE_SQR) {
      return lastPlayer;
    }

    this.cobblemonPatches$lastPlayerUuid = null;
    this.cobblemonPatches$lastInteractionTick = Long.MIN_VALUE;
    return null;
  }

  @Unique
  private static boolean cobblemonPatches$isViewingThisMachine(ServerPlayer player, TMMachineBlockEntity tmMachine) {
    return player.containerMenu instanceof TMMachineMenu menu && menu.getTmMachineEntity() == tmMachine;
  }
}
