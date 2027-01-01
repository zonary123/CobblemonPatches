package org.kingpixel.cobblemonpatches;


import org.kingpixel.cobblemonpatches.core.OpsUtil;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.berry.Berries;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import kotlin.Unit;
import net.minecraft.server.MinecraftServer;
import org.kingpixel.cobblemonpatches.command.CobblemonPatchesCommand;
import org.kingpixel.cobblemonpatches.config.ConfigManager;
import org.kingpixel.cobblemonpatches.config.ModConfig;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;
import org.kingpixel.cobblemonpatches.tms.TMObtainMethodUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entry point for Cobblemon Patches.
 * Initializes server lifecycle listeners and logs active runtime optimizations.
 */
public class CobblemonPatches {
  public static final String MOD_ID = "cobblemonpatches";
  public static final Logger LOGGER = LoggerFactory.getLogger("Cobblemon Patches");
  public static volatile MinecraftServer server = null;
  private static volatile boolean berryObserverRegistered = false;

  private CobblemonPatches() {
  }

  public static ModConfig getConfig() {
    return ConfigManager.getConfig();
  }

  /**
   * Initializes the mod during platform startup.
   */
  public static void init() {
    ConfigManager.load();
    if (getConfig().isDebug()) {
      LOGGER.info("🔍 Cobblemon Patches debug logging is ENABLED.");
    }
    LOGGER.info("""
      🛠️ Cobblemon Patches mod initialized.
      ⚡ Core performance optimizations and safety patches are now active.
      🔑 Caching for showdownId() and MoLang queries is enabled.
      📦 PCBox and PCStore iterator optimizations are active.
      🌿 Spawning, Observable event bus, and Pasture/Habitat optimizations are enabled.
      👤 Asynchronous loading and caching for NPC player textures are enabled.
      """);
    events();
  }

  /**
   * Registers lifecycle event listeners to maintain a global reference to the running MinecraftServer
   * and clear cached state across level unloads, datapack reloads, and server restarts.
   */
  private static void events() {
    if (!berryObserverRegistered) {
      berryObserverRegistered = true;
      Berries.INSTANCE.getObservable().subscribe(Priority.NORMAL, berries -> {
        CacheLifecycle.bumpBerryReloadGeneration();
        return Unit.INSTANCE;
      });
    }
    LifecycleEvent.SERVER_STARTING.register(minecraftServer -> {
      CobblemonPatches.server = minecraftServer;
      CacheLifecycle.bumpBerryReloadGeneration();
    });
    LifecycleEvent.SERVER_LEVEL_UNLOAD.register(CacheLifecycle::onLevelUnload);
    LifecycleEvent.SERVER_STOPPED.register(minecraftServer -> {
      CobblemonPatches.server = null;
      OpsUtil.clear();
      TMObtainMethodUtils.clearIndex();
      CacheLifecycle.onServerStopped();
    });
    CommandRegistrationEvent.EVENT.register(
        (dispatcher, registryAccess, selection) -> CobblemonPatchesCommand.register(dispatcher)
    );
  }
}
