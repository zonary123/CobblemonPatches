package org.kingpixel.cobblemonpatches.mixins.cobblemon.entity;

import com.bedrockk.molang.runtime.struct.VariableStruct;
import com.bedrockk.molang.runtime.value.StringValue;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.entity.npc.NPCPlayerModelType;
import com.cobblemon.mod.common.entity.npc.NPCPlayerTexture;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTextures;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.kingpixel.cobblemonpatches.CobblemonPatches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLConnection;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.players.GameProfileCache;
import org.kingpixel.cobblemonpatches.cache.CacheLifecycle;

/**
 * Mixin into {@link NPCEntity} providing asynchronous skin downloading
 * and Caffeine profile texture caching to prevent main-thread HTTP stalls.
 */
@Mixin(value = NPCEntity.class, remap = false)
public abstract class NPCEntityMixin extends AgeableMob {

  @Shadow(remap = false)
  public abstract Set<String> getAppliedAspects();

  @Shadow(remap = false)
  public abstract void updateAspects();

  @Shadow(remap = false)
  public abstract VariableStruct getData();

  /**
   * Caffeine cache storing resolved {@link NPCPlayerTexture} by lowercase player username.
   */
  @Unique
  private static final int cobblemonpatches$MAX_TEXTURE_BYTES = 2 * 1024 * 1024;

  @Unique
  private static final Cache<String, NPCPlayerTexture> cobblemonpatches$PROFILE_TEXTURE_CACHE = Caffeine.newBuilder()
    .maximumSize(500)
    .expireAfterAccess(1, TimeUnit.DAYS)
    .build();

  /**
   * Caffeine cache storing raw downloaded texture byte arrays by URI string.
   */
  @Unique
  private static final Cache<String, byte[]> cobblemonpatches$URI_CACHE = Caffeine.newBuilder()
    .maximumSize(1000)
    .expireAfterAccess(1, TimeUnit.DAYS)
    .build();

  /**
   * Map of in-flight asynchronous texture lookups to prevent duplicate concurrent network queries.
   */
  @Unique
  private static final ConcurrentHashMap<String, CompletableFuture<NPCPlayerTexture>> cobblemonpatches$PENDING_LOOKUPS = new ConcurrentHashMap<>();

  static {
    CacheLifecycle.registerServerStopHook(() -> {
      cobblemonpatches$PROFILE_TEXTURE_CACHE.invalidateAll();
      cobblemonpatches$URI_CACHE.invalidateAll();
      cobblemonpatches$PENDING_LOOKUPS.clear();
    });
  }

  /**
   * Protected entity constructor.
   *
   * @param entityType entity type
   * @param world      world level
   */
  protected NPCEntityMixin(EntityType<? extends AgeableMob> entityType, Level world) {
    super(entityType, world);
  }

  /**
   * Asynchronously resolves and applies player skin texture by username with Caffeine caching.
   *
   * @param username Minecraft player username
   * @param ci       callback info
   */
  @Inject(method = "loadTextureFromGameProfileName", at = @At("HEAD"), cancellable = true, remap = false)
  private void cobblemonpatches$loadTextureFromGameProfileName(String username, CallbackInfo ci) {
    ci.cancel();

    if (username == null || username.isBlank()) {
      return;
    }

    String trimmedName = username.trim();
    String cacheKey = trimmedName.toLowerCase(Locale.ROOT);

    NPCPlayerTexture cached = cobblemonpatches$PROFILE_TEXTURE_CACHE.getIfPresent(cacheKey);
    if (cached != null) {
      if (CobblemonPatches.getConfig().isDebug()) {
        CobblemonPatches.LOGGER.info("[NPCEntity] Using cached profile texture for '{}'", trimmedName);
      }
      cobblemonpatches$applyTexture(cached, trimmedName);
      return;
    }

    MinecraftServer currentServer = this.getServer();
    if (currentServer == null) {
      return;
    }

    CompletableFuture<NPCPlayerTexture> newFuture = new CompletableFuture<>();
    CompletableFuture<NPCPlayerTexture> existing = cobblemonpatches$PENDING_LOOKUPS.putIfAbsent(cacheKey, newFuture);
    CompletableFuture<NPCPlayerTexture> activeFuture;
    if (existing != null) {
      activeFuture = existing;
    } else {
      activeFuture = newFuture;
      newFuture.whenComplete((res, err) -> cobblemonpatches$PENDING_LOOKUPS.remove(cacheKey, newFuture));
      cobblemonpatches$fetchPlayerTextureAsync(currentServer, trimmedName, cacheKey, newFuture);
    }

    activeFuture.thenAccept(npcTexture -> {
      if (npcTexture != null) {
        currentServer.execute(() -> {
          if (this.isAlive() && !this.isRemoved()) {
            if (CobblemonPatches.getConfig().isDebug()) {
              CobblemonPatches.LOGGER.info("[NPCEntity] Applied asynchronously fetched texture for '{}'", trimmedName);
            }
            cobblemonpatches$applyTexture(npcTexture, trimmedName);
          }
        });
      }
    });
  }

  /**
   * Asynchronously downloads and applies texture data from an arbitrary URI with caching.
   *
   * @param uri   texture URI
   * @param model NPC player model type
   * @param ci    callback info
   */
  @Inject(method = "loadTexture", at = @At("HEAD"), cancellable = true, remap = false)
  private void cobblemonpatches$loadTexture(URI uri, NPCPlayerModelType model, CallbackInfo ci) {
    ci.cancel();

    if (uri == null) {
      return;
    }

    String urlStr = uri.toString();
    byte[] cachedBytes = cobblemonpatches$URI_CACHE.getIfPresent(urlStr);
    if (cachedBytes != null) {
      if (CobblemonPatches.getConfig().isDebug()) {
        CobblemonPatches.LOGGER.info("[NPCEntity] Using cached URI texture for '{}'", urlStr);
      }
      cobblemonpatches$applyModelAndAspects(cachedBytes, model);
      return;
    }

    MinecraftServer currentServer = this.getServer();
    if (currentServer == null) {
      return;
    }

    CompletableFuture.runAsync(() -> {
      byte[] bytes = cobblemonpatches$getOrDownloadUriBytes(uri, urlStr);
      if (bytes != null && currentServer.isRunning()) {
        currentServer.execute(() -> {
          if (this.isAlive() && !this.isRemoved()) {
            cobblemonpatches$applyModelAndAspects(bytes, model);
          }
        });
      }
    }, Util.ioPool());
  }

  /**
   * Dispatches an asynchronous player game profile lookup and subsequent texture fetch.
   *
   * @param server   Minecraft server instance
   * @param username player username
   * @param cacheKey lowercase cache key
   * @param future   completion future already registered in {@code PENDING_LOOKUPS}
   */
  @Unique
  private static void cobblemonpatches$fetchPlayerTextureAsync(
    MinecraftServer server,
    String username,
    String cacheKey,
    CompletableFuture<NPCPlayerTexture> future
  ) {
    CompletableFuture<Optional<GameProfile>> profileLookup;
    GameProfileCache profileCache = server.getProfileCache();
    if (profileCache != null) {
      profileLookup = profileCache.getAsync(username);
    } else {
      profileLookup = CompletableFuture.completedFuture(Optional.empty());
    }

    profileLookup.whenCompleteAsync((cachedProfile, throwable) -> {
      try {
        if (throwable == null && cachedProfile != null && cachedProfile.isPresent()) {
          if (cobblemonpatches$tryResolveProfileTextures(server, cachedProfile.get(), username, cacheKey, future)) {
            return;
          }
        }

        AtomicBoolean callbackInvoked = new AtomicBoolean(false);
        server.getProfileRepository().findProfilesByNames(new String[]{username}, new ProfileLookupCallback() {
          @Override
          public void onProfileLookupSucceeded(GameProfile profile) {
            callbackInvoked.set(true);
            if (!cobblemonpatches$tryResolveProfileTextures(server, profile, username, cacheKey, future)) {
              future.complete(null);
            }
          }

          @Override
          public void onProfileLookupFailed(String profileName, Exception exception) {
            callbackInvoked.set(true);
            Cobblemon.LOGGER.error("Unable to load texture for game profile name: {}", username, exception);
            future.complete(null);
          }
        });
        if (!callbackInvoked.get() && !future.isDone()) {
          future.complete(null);
        }
      } catch (Exception e) {
        Cobblemon.LOGGER.error("Exception during profile lookup for game profile name: {}", username, e);
        future.complete(null);
      }
    }, Util.ioPool());
  }

  /**
   * Downloads and constructs an {@link NPCPlayerTexture} from a Mojang session profile result.
   *
   * @return {@code true} if resolved and completed successfully, {@code false} otherwise
   */
  @Unique
  private static boolean cobblemonpatches$tryResolveProfileTextures(
    MinecraftServer server,
    GameProfile profile,
    String username,
    String cacheKey,
    CompletableFuture<NPCPlayerTexture> future
  ) {
    try {
      ProfileResult profileResult = server.getSessionService().fetchProfile(profile.getId(), false);
      if (profileResult == null || profileResult.profile() == null) {
        Cobblemon.LOGGER.warn("Failed to fetch session profile for game profile name: {}", username);
        return false;
      }

      MinecraftProfileTextures textures = server.getSessionService().getTextures(profileResult.profile());
      MinecraftProfileTexture skin = textures.skin();
      if (skin == null || skin.getUrl() == null) {
        Cobblemon.LOGGER.warn("No skin texture found for game profile name: {}", username);
        return false;
      }

      NPCPlayerModelType model = cobblemonpatches$parseModelType(skin.getMetadata("model"));
      byte[] textureBytes = cobblemonpatches$getOrDownloadUriBytes(new URI(skin.getUrl()), skin.getUrl());

      if (textureBytes != null && textureBytes.length > 0) {
        NPCPlayerTexture npcTexture = new NPCPlayerTexture(textureBytes, model);
        cobblemonpatches$PROFILE_TEXTURE_CACHE.put(cacheKey, npcTexture);
        future.complete(npcTexture);
        return true;
      }
      return false;
    } catch (Exception e) {
      Cobblemon.LOGGER.error("Error resolving profile textures for game profile name: {}", username, e);
      return false;
    }
  }

  /**
   * Parses model type from metadata string, falling back to DEFAULT.
   *
   * @param modelMetadata model metadata string (e.g. slim)
   * @return resolved model type enum
   */
  @Unique
  private static NPCPlayerModelType cobblemonpatches$parseModelType(String modelMetadata) {
    String modelStr = (modelMetadata != null ? modelMetadata : "default").toUpperCase(Locale.ROOT);
    try {
      return NPCPlayerModelType.valueOf(modelStr);
    } catch (IllegalArgumentException ignored) {
      return NPCPlayerModelType.DEFAULT;
    }
  }

  /**
   * Retrieves texture bytes from URI cache or downloads them if not cached.
   *
   * @param uri    texture URI
   * @param urlStr string representation of URI
   * @return byte array or null
   */
  @Unique
  private static byte[] cobblemonpatches$getOrDownloadUriBytes(URI uri, String urlStr) {
    byte[] cachedBytes = cobblemonpatches$URI_CACHE.getIfPresent(urlStr);
    if (cachedBytes != null) {
      return cachedBytes;
    }

    byte[] downloaded = cobblemonpatches$downloadTextureBytes(uri);
    if (downloaded != null && downloaded.length > 0) {
      cobblemonpatches$URI_CACHE.put(urlStr, downloaded);
      return downloaded;
    }
    return null;
  }

  /**
   * Synchronously downloads raw texture bytes over HTTP/HTTPS after blocking local/private network
   * addresses, rejecting non-200 HTTP responses (such as 3xx redirects), and capping maximum
   * response size to prevent SSRF, local file read, corrupt HTML caching, and OOM DoS.
   *
   * @param uri download target URI
   * @return raw byte content or null
   */
  @Unique
  private static byte[] cobblemonpatches$downloadTextureBytes(URI uri) {
    HttpURLConnection httpConnection = null;
    try {
      String scheme = uri.getScheme();
      if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
        Cobblemon.LOGGER.warn("Blocked disallowed NPC texture URI scheme: {}", uri);
        return null;
      }

      String host = uri.getHost();
      if (host == null || host.isBlank()) {
        return null;
      }

      for (InetAddress address : InetAddress.getAllByName(host)) {
        if (cobblemonpatches$isPrivateOrReservedAddress(address)) {
          Cobblemon.LOGGER.warn("Blocked private/local NPC texture URI host: {}", host);
          return null;
        }
      }

      URLConnection connection = uri.toURL().openConnection();
      connection.setConnectTimeout(5000);
      connection.setReadTimeout(5000);
      if (connection instanceof HttpURLConnection http) {
        httpConnection = http;
        httpConnection.setInstanceFollowRedirects(false);
        int responseCode = httpConnection.getResponseCode();
        if (responseCode != HttpURLConnection.HTTP_OK) {
          Cobblemon.LOGGER.warn("Rejected non-200 HTTP status ({}) for NPC texture URI: {}", responseCode, uri);
          return null;
        }
      }

      long contentLength = connection.getContentLengthLong();
      if (contentLength > cobblemonpatches$MAX_TEXTURE_BYTES) {
        Cobblemon.LOGGER.warn("Blocked oversized NPC texture ({} bytes) from URI: {}", contentLength, uri);
        return null;
      }

      try (InputStream in = connection.getInputStream()) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
          total += read;
          if (total > cobblemonpatches$MAX_TEXTURE_BYTES) {
            Cobblemon.LOGGER.warn("Aborted oversized NPC texture download (> {} bytes) from URI: {}", cobblemonpatches$MAX_TEXTURE_BYTES, uri);
            return null;
          }
          out.write(buffer, 0, read);
        }
        return out.toByteArray();
      }
    } catch (Exception e) {
      Cobblemon.LOGGER.error("Failed to download texture bytes from URI: {}", uri, e);
      return null;
    } finally {
      if (httpConnection != null) {
        httpConnection.disconnect();
      }
    }
  }

  @Unique
  private static boolean cobblemonpatches$isPrivateOrReservedAddress(InetAddress address) {
    if (address.isAnyLocalAddress()
        || address.isLoopbackAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isMulticastAddress()) {
      return true;
    }

    byte[] raw = address.getAddress();
    if (raw.length == 4) {
      int b0 = raw[0] & 0xFF;
      int b1 = raw[1] & 0xFF;
      // Carrier-grade NAT 100.64.0.0/10
      return b0 == 100 && (b1 >= 64 && b1 <= 127);
    }
    if (address instanceof Inet6Address && raw.length == 16) {
      int b0 = raw[0] & 0xFF;
      // IPv6 Unique Local Address (fc00::/7)
      return (b0 & 0xFE) == 0xFC;
    }
    return false;
  }

  /**
   * Applies the downloaded player texture and updates Molang username variable.
   *
   * @param playerTexture player texture wrapper
   * @param username      player username
   */
  @Unique
  private void cobblemonpatches$applyTexture(NPCPlayerTexture playerTexture, String username) {
    cobblemonpatches$applyModelAndAspects(playerTexture.getTexture(), playerTexture.getModel());
    this.getData().setDirectly("player_texture_username", new StringValue(username));
  }

  /**
   * Applies skin model aspect and updates NPC data tracker.
   *
   * @param bytes raw texture bytes
   * @param model player model type
   */
  @Unique
  private void cobblemonpatches$applyModelAndAspects(byte[] bytes, NPCPlayerModelType model) {
    this.getAppliedAspects().remove("model-default");
    this.getAppliedAspects().remove("model-slim");
    this.getAppliedAspects().add("model-" + model.name().toLowerCase(Locale.ROOT));
    this.getEntityData().set(NPCEntity.Companion.getNPC_PLAYER_TEXTURE(), new NPCPlayerTexture(bytes, model));
    this.updateAspects();
  }
}
