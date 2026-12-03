package org.kingpixel.cobblemonpatches.util;

import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.tms.TechnicalMachine;
import com.cobblemon.mod.common.block.entity.TMMachineBlockEntity;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.kingpixel.cobblemonpatches.CobblemonPatches;

/**
 * Optional soft-dependency bridge that forwards TM crafting events to CobbleUtils
 * when CobbleUtils is installed on the server, without requiring a hard dependency.
 */
public final class TMCraftEventBridge {

  private static volatile boolean initialized = false;
  private static volatile MethodHandle emitHandle = null;

  private TMCraftEventBridge() {
  }

  public static boolean isAvailable() {
    if (!initialized) {
      init();
    }
    return emitHandle != null;
  }

  private static synchronized void init() {
    if (initialized) {
      return;
    }
    try {
      Class<?> eventsClass = Class.forName("com.kingpixel.cobbleutils.events.CobbleUtilsEvents");
      MethodType mt = MethodType.methodType(
        void.class,
        ServerPlayer.class,
        ItemStack.class,
        MoveTemplate.class,
        TechnicalMachine.class,
        TMMachineBlockEntity.class,
        Level.class,
        BlockPos.class
      );
      emitHandle = MethodHandles.publicLookup().findStatic(eventsClass, "emitTMCraft", mt);
    } catch (ClassNotFoundException | NoSuchMethodException ignored) {
      emitHandle = null;
    } catch (Throwable t) {
      CobblemonPatches.LOGGER.warn("Failed to initialize CobbleUtils TM craft event bridge", t);
      emitHandle = null;
    } finally {
      initialized = true;
    }
  }

  public static void emit(
    ServerPlayer player,
    ItemStack itemStack,
    MoveTemplate move,
    TechnicalMachine tm,
    TMMachineBlockEntity blockEntity,
    Level level,
    BlockPos pos
  ) {
    if (!isAvailable()) {
      return;
    }
    try {
      emitHandle.invokeExact(player, itemStack, move, tm, blockEntity, level, pos);
    } catch (Throwable t) {
      CobblemonPatches.LOGGER.error("Error forwarding TM craft event to CobbleUtils", t);
    }
  }
}
