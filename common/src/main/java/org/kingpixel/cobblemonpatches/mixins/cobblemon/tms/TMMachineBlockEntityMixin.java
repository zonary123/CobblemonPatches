package org.kingpixel.cobblemonpatches.mixins.cobblemon.tms;

import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.tms.TechnicalMachine;
import com.cobblemon.mod.common.api.tms.TechnicalMachines;
import com.cobblemon.mod.common.block.entity.TMMachineBlockEntity;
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

  protected TMMachineBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
    super(type, pos, state);
  }

  @Shadow
  public abstract String getActiveMove();

  @Unique
  private UUID cobblemonPatches$lastPlayerUuid;

  @Inject(method = "createMenu", at = @At("HEAD"), remap = true)
  private void cobblemonPatches$onCreateMenu(
    int syncId,
    Inventory playerInventory,
    CallbackInfoReturnable<AbstractContainerMenu> cir
  ) {
    if (playerInventory.player instanceof ServerPlayer serverPlayer) {
      this.cobblemonPatches$lastPlayerUuid = serverPlayer.getUUID();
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

      ServerPlayer player = null;
      if (this.level instanceof ServerLevel serverLevel) {
        if (this.cobblemonPatches$lastPlayerUuid != null) {
          player = serverLevel.getServer().getPlayerList().getPlayer(this.cobblemonPatches$lastPlayerUuid);
        }
        if (player == null) {
          var nearest = serverLevel.getNearestPlayer(
            this.worldPosition.getX() + 0.5,
            this.worldPosition.getY() + 0.5,
            this.worldPosition.getZ() + 0.5,
            12.0,
            false
          );
          if (nearest instanceof ServerPlayer serverPlayer) {
            player = serverPlayer;
          }
        }
      }

      TMMachineBlockEntity tmMachine = (TMMachineBlockEntity) (Object) this;
      TMCraftEventBridge.emit(player, craftedStack, move, tm, tmMachine, this.level, this.worldPosition);
    } catch (Exception e) {
      CobblemonPatches.LOGGER.error("Error in TMMachineBlockEntityMixin#cobblemonPatches$onCraftTM", e);
    }
  }
}
