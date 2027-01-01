package org.kingpixel.cobblemonpatches.cache;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.world.level.Level;
import org.kingpixel.cobblemonpatches.CobblemonPatches;

/**
 * Central lifecycle registry allowing mixins to register cache cleanup hooks without
 * forcing non-mixin classes to reference {@code @Mixin} classes directly.
 */
public final class CacheLifecycle {

  private static final List<Runnable> SERVER_STOP_HOOKS = new CopyOnWriteArrayList<>();
  private static final List<Consumer<Level>> LEVEL_UNLOAD_HOOKS = new CopyOnWriteArrayList<>();
  private static final AtomicInteger BERRY_RELOAD_GENERATION = new AtomicInteger(0);

  private CacheLifecycle() {
  }

  public static void registerServerStopHook(Runnable hook) {
    if (hook != null) {
      SERVER_STOP_HOOKS.add(hook);
    }
  }

  public static void registerLevelUnloadHook(Consumer<Level> hook) {
    if (hook != null) {
      LEVEL_UNLOAD_HOOKS.add(hook);
    }
  }

  public static void onServerStopped() {
    BERRY_RELOAD_GENERATION.incrementAndGet();
    for (Runnable hook : SERVER_STOP_HOOKS) {
      try {
        hook.run();
      } catch (Exception e) {
        CobblemonPatches.LOGGER.error("Error running server stop cache cleanup hook", e);
      }
    }
  }

  public static void onLevelUnload(Level level) {
    if (level == null) {
      return;
    }
    for (Consumer<Level> hook : LEVEL_UNLOAD_HOOKS) {
      try {
        hook.accept(level);
      } catch (Exception e) {
        CobblemonPatches.LOGGER.error("Error running level unload cache cleanup hook", e);
      }
    }
  }

  public static int getBerryReloadGeneration() {
    return BERRY_RELOAD_GENERATION.get();
  }

  public static void bumpBerryReloadGeneration() {
    BERRY_RELOAD_GENERATION.incrementAndGet();
  }
}
