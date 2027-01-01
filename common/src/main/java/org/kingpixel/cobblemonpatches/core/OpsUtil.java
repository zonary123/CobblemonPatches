package org.kingpixel.cobblemonpatches.core;


import org.kingpixel.cobblemonpatches.CobblemonPatches;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;

/**
 * Utility class providing cached {@link DynamicOps} backed by the current server's {@link RegistryAccess}.
 * Avoids rebuilding registry ops repeatedly during NBT serialization operations.
 */
public class OpsUtil {

  private static volatile DynamicOps<Tag> ops;

  private OpsUtil() {
  }

  /**
   * Retrieves or initializes the cached RegistryOps instance for NbtElement operations.
   *
   * @return the cached DynamicOps instance, or NbtOps.INSTANCE if unavailable
   */
  public static DynamicOps<Tag> getOps() {
    DynamicOps<Tag> current = ops;
    if (current != null) {
      return current;
    }
    MinecraftServer currentServer = CobblemonPatches.server;
    if (currentServer != null) {
      try {
        RegistryAccess registryManager = currentServer.registryAccess();
        if (registryManager != null) {
          current = RegistryOps.create(NbtOps.INSTANCE, registryManager);
          ops = current;
          return current;
        }
      } catch (Exception e) {
        CobblemonPatches.LOGGER.error("Failed to create RegistryOps", e);
      }
    }
    return NbtOps.INSTANCE;
  }

  /**
   * Clears the cached DynamicOps instance when the server stops or lifecycle resets.
   */
  public static void clear() {
    ops = null;
  }
}
