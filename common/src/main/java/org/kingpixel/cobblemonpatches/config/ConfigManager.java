package org.kingpixel.cobblemonpatches.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.architectury.platform.Platform;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.kingpixel.cobblemonpatches.CobblemonPatches;

/**
 * Handles loading, saving, and managing configuration for Cobblemon Patches.
 */
public class ConfigManager {
  private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
  private static final Path CONFIG_PATH = Platform.getConfigFolder().resolve("cobblemonpatches.json");
  private static final Object LOAD_LOCK = new Object();
  private static volatile ModConfig config;

  private ConfigManager() {
  }

  public static ModConfig getConfig() {
    ModConfig current = config;
    if (current == null) {
      return load();
    }
    return current;
  }

  public static ModConfig load() {
    synchronized (LOAD_LOCK) {
      extractWiki();
      if (Files.exists(CONFIG_PATH)) {
        try (BufferedReader reader = Files.newBufferedReader(CONFIG_PATH)) {
          ModConfig loaded = GSON.fromJson(reader, ModConfig.class);
          if (loaded != null) {
            config = loaded;
            save();
            return loaded;
          }
          CobblemonPatches.LOGGER.error(
              "cobblemonpatches.json parsed as empty/null; using defaults in memory without overwriting the file."
          );
        } catch (Exception e) {
          CobblemonPatches.LOGGER.error(
              "Failed to parse cobblemonpatches.json; using defaults in memory without overwriting the file.",
              e
          );
        }
        ModConfig fallback = new ModConfig();
        config = fallback;
        return fallback;
      }

      ModConfig defaults = new ModConfig();
      config = defaults;
      save();
      return defaults;
    }
  }

  public static void extractWiki() {
    try {
      Path wikiDir = Platform.getConfigFolder().resolve("cobblemonpatches");
      if (!Files.exists(wikiDir)) {
        Files.createDirectories(wikiDir);
      }
      Path wikiFile = wikiDir.resolve("WIKI.md");
      try (InputStream in = CobblemonPatches.class.getClassLoader().getResourceAsStream("WIKI.md")) {
        if (in != null) {
          Files.copy(in, wikiFile, StandardCopyOption.REPLACE_EXISTING);
        }
      }
    } catch (Exception e) {
      CobblemonPatches.LOGGER.error("Failed to extract WIKI.md", e);
    }
  }

  public static void save() {
    synchronized (LOAD_LOCK) {
      ModConfig current = config;
      if (current == null) {
        return;
      }
      try {
        Path parent = CONFIG_PATH.getParent();
        if (parent != null && !Files.exists(parent)) {
          Files.createDirectories(parent);
        }
        try (BufferedWriter writer = Files.newBufferedWriter(CONFIG_PATH)) {
          GSON.toJson(current, writer);
        }
      } catch (IOException e) {
        CobblemonPatches.LOGGER.error("Failed to save cobblemonpatches.json config.", e);
      }
    }
  }
}
