package org.kingpixel.cobblemonpatches.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.kingpixel.cobblemonpatches.config.ConfigManager;
import org.kingpixel.cobblemonpatches.config.ModConfig;

/**
 * Registers administrative commands for Cobblemon Patches.
 */
public final class CobblemonPatchesCommand {

  private static final String ROOT_LITERAL = "cobblemonpatches";
  private static final String RELOAD_LITERAL = "reload";
  private static final int REQUIRED_PERMISSION_LEVEL = 2;

  private CobblemonPatchesCommand() {
  }

  /**
   * Registers the {@code /cobblemonpatches reload} command.
   *
   * @param dispatcher the command dispatcher
   */
  public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
    dispatcher.register(
        Commands.literal(ROOT_LITERAL)
            .requires(source -> source.hasPermission(REQUIRED_PERMISSION_LEVEL))
            .then(Commands.literal(RELOAD_LITERAL)
                .executes(ctx -> executeReload(ctx.getSource())))
    );
  }

  private static int executeReload(CommandSourceStack source) {
    ModConfig reloaded = ConfigManager.load();
    source.sendSuccess(
        () -> Component.literal(
            "[CobblemonPatches] Config reloaded (debug=" + reloaded.isDebug()
                + ", enableDupePatches=" + reloaded.isEnableDupePatches()
                + ", autosaveStoresPerTick=" + reloaded.getAutosaveStoresPerTick()
                + "). Note: re-enabling mixins skipped at startup requires a restart."
        ),
        true
    );
    CobblemonPatches.LOGGER.info(
        "Reloaded cobblemonpatches.json via command by {}.",
        source.getTextName()
    );
    return Command.SINGLE_SUCCESS;
  }
}
