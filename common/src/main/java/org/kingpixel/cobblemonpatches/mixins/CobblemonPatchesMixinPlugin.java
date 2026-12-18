package org.kingpixel.cobblemonpatches.mixins;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixin config plugin that allows disabling anti-dupe mixins cleanly at bootstrap time via
 * {@code config/cobblemonpatches.json} before any target class bytecode is transformed.
 * <p>
 * Uses only JDK and Gson APIs to avoid premature classloading of Minecraft, Architectury,
 * or Cobblemon classes during Mixin initialization.
 */
public final class CobblemonPatchesMixinPlugin implements IMixinConfigPlugin {

  private static final Logger LOGGER = LoggerFactory.getLogger("Cobblemon Patches");
  private static final String DUPE_PREFIX = "org.kingpixel.cobblemonpatches.mixins.exploits.dupe.";

  private boolean enableDupePatches = true;
  private boolean enableTMMachineMenuDupeFix = true;
  private boolean enableGravityBlockDupeFix = true;
  private boolean enableTripwireDupeFix = true;
  private boolean enablePistonDupeFix = true;
  private boolean enableHopperDupeFix = true;
  private boolean enableDispenserDupeFix = true;
  private boolean enableEntityInventoryDupeFix = true;
  private boolean enableInventoryPacketDupeFix = true;
  private boolean enableBookBanFix = true;

  @Override
  public void onLoad(String mixinPackage) {
    loadConfigFlags();
  }

  private void loadConfigFlags() {
    Path configPath = resolveConfigPath();
    if (!Files.exists(configPath)) {
      return;
    }

    try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
      JsonElement parsed = JsonParser.parseReader(reader);
      if (parsed == null || !parsed.isJsonObject()) {
        return;
      }
      JsonObject json = parsed.getAsJsonObject();
      this.enableDupePatches = readBoolean(json, "enableDupePatches", true);
      this.enableTMMachineMenuDupeFix = readBoolean(json, "enableTMMachineMenuDupeFix", true);
      this.enableGravityBlockDupeFix = readBoolean(json, "enableGravityBlockDupeFix", true);
      this.enableTripwireDupeFix = readBoolean(json, "enableTripwireDupeFix", true);
      this.enablePistonDupeFix = readBoolean(json, "enablePistonDupeFix", true);
      this.enableHopperDupeFix = readBoolean(json, "enableHopperDupeFix", true);
      this.enableDispenserDupeFix = readBoolean(json, "enableDispenserDupeFix", true);
      this.enableEntityInventoryDupeFix = readBoolean(json, "enableEntityInventoryDupeFix", true);
      this.enableInventoryPacketDupeFix = readBoolean(json, "enableInventoryPacketDupeFix", true);
      this.enableBookBanFix = readBoolean(json, "enableBookBanFix", true);
    } catch (Exception e) {
      LOGGER.warn("Could not pre-read cobblemonpatches.json in MixinPlugin; using default anti-dupe flags.", e);
    }
  }

  private static Path resolveConfigPath() {
    try {
      Class<?> fabricLoaderClass = Class.forName("net.fabricmc.loader.api.FabricLoader");
      Object instance = fabricLoaderClass.getMethod("getInstance").invoke(null);
      Object configDir = fabricLoaderClass.getMethod("getConfigDir").invoke(instance);
      if (configDir instanceof Path path) {
        return path.resolve("cobblemonpatches.json");
      }
    } catch (Throwable ignored) {
      // Not running on Fabric
    }

    try {
      Class<?> fmlPathsClass = Class.forName("net.neoforged.fml.loading.FMLPaths");
      Object configDirEnum = fmlPathsClass.getField("CONFIGDIR").get(null);
      Object configDir = fmlPathsClass.getMethod("get").invoke(configDirEnum);
      if (configDir instanceof Path path) {
        return path.resolve("cobblemonpatches.json");
      }
    } catch (Throwable ignored) {
      // Not running on NeoForge
    }

    return Paths.get("config", "cobblemonpatches.json");
  }

  private static boolean readBoolean(JsonObject json, String key, boolean defaultValue) {
    JsonElement element = json.get(key);
    if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
      return element.getAsBoolean();
    }
    return defaultValue;
  }

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    if (!mixinClassName.startsWith(DUPE_PREFIX)) {
      return true;
    }

    if (!this.enableDupePatches) {
      LOGGER.info("Skipping anti-dupe mixin {} (enableDupePatches=false)", mixinClassName);
      return false;
    }

    String simpleName = mixinClassName.substring(DUPE_PREFIX.length());
    boolean enabled = switch (simpleName) {
      case "TMMachineBlockMixin" -> this.enableTMMachineMenuDupeFix;
      case "FallingBlockEntityMixin" -> this.enableGravityBlockDupeFix;
      case "TripWireHookBlockMixin" -> this.enableTripwireDupeFix;
      case "PistonBaseBlockMixin" -> this.enablePistonDupeFix;
      case "HopperBlockEntityMixin" -> this.enableHopperDupeFix;
      case "DispenserBlockMixin", "DropperBlockMixin", "CrafterBlockMixin" -> this.enableDispenserDupeFix;
      case "AbstractHorseMixin", "PlayerEntityMixin" -> this.enableEntityInventoryDupeFix;
      case "ServerGamePacketListenerImplMixin" -> this.enableInventoryPacketDupeFix || this.enableBookBanFix;
      default -> true;
    };

    if (!enabled) {
      LOGGER.info("Skipping anti-dupe mixin {} (disabled in cobblemonpatches.json)", simpleName);
    }
    return enabled;
  }

  @Override
  public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
  }

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
  }

  @Override
  public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
  }
}
