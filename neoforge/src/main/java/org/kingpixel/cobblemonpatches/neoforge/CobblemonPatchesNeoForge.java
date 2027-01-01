package org.kingpixel.cobblemonpatches.neoforge;

import com.cobblemon.mod.common.block.SaccharineLeafBlock;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import org.kingpixel.cobblemonpatches.CobblemonPatches;

@Mod(CobblemonPatches.MOD_ID)
public class CobblemonPatchesNeoForge {

  public CobblemonPatchesNeoForge() {
    CobblemonPatches.init();
    NeoForge.EVENT_BUS.addListener(BonemealEvent.class, event -> {
      if (CobblemonPatches.getConfig().isDisableSaccharineLeavesBonemeal()
          && event.getState().getBlock() instanceof SaccharineLeafBlock) {
        event.setSuccessful(false);
        event.setCanceled(true);
      }
    });
  }
}
