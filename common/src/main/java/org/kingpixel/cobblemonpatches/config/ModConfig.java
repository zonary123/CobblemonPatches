package org.kingpixel.cobblemonpatches.config;

import lombok.Getter;
import lombok.Setter;

/**
 * Configuration options for Cobblemon Patches.
 */
@Getter
@Setter
public class ModConfig {
  private boolean debug = false;

  private int battleInactivityTimeoutSeconds = 120;

  private String battleInactivityTimeoutMessage = "&cBattle timed out due to inactivity.";

  private int autosaveStoresPerTick = 2;

  private boolean enableTMObtainMethodPatch = true;

  private boolean enableTMCraftEventPatch = true;

  private boolean disableSaccharineLeavesBonemeal = true;

  private boolean enableDupePatches = true;

  private boolean enableTMMachineMenuDupeFix = true;

  private boolean enablePokemonHeldItemDupeFix = true;

  private boolean enableGravityBlockDupeFix = true;

  private boolean enableTripwireDupeFix = true;

  private boolean enablePistonDupeFix = true;

  private boolean enableHopperDupeFix = true;

  private boolean enableDispenserDupeFix = true;

  private boolean enableEntityInventoryDupeFix = true;

  private boolean enableInventoryPacketDupeFix = true;

  private boolean enableBookBanFix = true;

  public ModConfig() {
    // Default constructor for GSON deserialization
  }

  public boolean isTMMachineMenuDupeFixEnabled() {
    return this.enableDupePatches && this.enableTMMachineMenuDupeFix;
  }

  public boolean isPokemonHeldItemDupeFixEnabled() {
    return this.enableDupePatches && this.enablePokemonHeldItemDupeFix;
  }

  public boolean isGravityBlockDupeFixEnabled() {
    return this.enableDupePatches && this.enableGravityBlockDupeFix;
  }

  public boolean isTripwireDupeFixEnabled() {
    return this.enableDupePatches && this.enableTripwireDupeFix;
  }

  public boolean isPistonDupeFixEnabled() {
    return this.enableDupePatches && this.enablePistonDupeFix;
  }

  public boolean isHopperDupeFixEnabled() {
    return this.enableDupePatches && this.enableHopperDupeFix;
  }

  public boolean isDispenserDupeFixEnabled() {
    return this.enableDupePatches && this.enableDispenserDupeFix;
  }

  public boolean isEntityInventoryDupeFixEnabled() {
    return this.enableDupePatches && this.enableEntityInventoryDupeFix;
  }

  public boolean isInventoryPacketDupeFixEnabled() {
    return this.enableDupePatches && this.enableInventoryPacketDupeFix;
  }

  public boolean isBookBanFixEnabled() {
    return this.enableDupePatches && this.enableBookBanFix;
  }
}
