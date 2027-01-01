package org.kingpixel.cobblemonpatches.mixins.cobblemon.spawning;

import com.cobblemon.mod.common.api.habitats.HabitatPool;
import com.cobblemon.mod.common.api.habitats.HabitatSpawn;
import com.cobblemon.mod.common.api.spawning.IntRanges;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import kotlin.ranges.IntRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Caches {@link HabitatPool#getPhaseCount()} with a zero-allocation structural fingerprint
 * and computes unique phases with a primitive {@link IntOpenHashSet} instead of allocating
 * flattened lists and boxed HashSets on every call.
 */
@Mixin(value = HabitatPool.class, remap = false)
public abstract class HabitatPoolMixin {

  @Shadow private List<HabitatSpawn> spawns;

  @Unique private List<HabitatSpawn> cobblemonPatches$cachedSpawnsRef;
  @Unique private long cobblemonPatches$cachedFingerprint;
  @Unique private int cobblemonPatches$cachedPhaseCount = 1;
  @Unique private boolean cobblemonPatches$hasCachedValue;

  /**
   * @author CobblemonPatches
   * @reason Avoids repeated flatMap/flatten/toSet allocations on HabitatPool.getPhaseCount()
   *         while detecting in-place phase mutations and preventing Integer.MAX_VALUE overflow.
   */
  @Overwrite
  public final int getPhaseCount() {
    List<HabitatSpawn> currentSpawns = this.spawns;
    int spawnCount = currentSpawns == null ? 0 : currentSpawns.size();
    long fingerprint = cobblemonPatches$computeFingerprint(currentSpawns, spawnCount);
    if (this.cobblemonPatches$hasCachedValue
        && currentSpawns == this.cobblemonPatches$cachedSpawnsRef
        && fingerprint == this.cobblemonPatches$cachedFingerprint) {
      return this.cobblemonPatches$cachedPhaseCount;
    }

    int phaseCount = 1;
    if (spawnCount > 0) {
      IntOpenHashSet phases = new IntOpenHashSet(8);
      for (int i = 0; i < spawnCount; i++) {
        IntRanges intRanges = currentSpawns.get(i).getPhases();
        if (intRanges == null) {
          continue;
        }
        List<IntRange> ranges = intRanges.getRanges();
        if (ranges == null) {
          continue;
        }
        for (int j = 0; j < ranges.size(); j++) {
          IntRange range = ranges.get(j);
          int first = range.getFirst();
          int last = range.getLast();
          if (first <= last) {
            int value = first;
            while (true) {
              phases.add(value);
              if (value == last) {
                break;
              }
              value++;
            }
          }
        }
      }
      if (phases.size() > 1) {
        phaseCount = phases.size();
      }
    }

    this.cobblemonPatches$cachedSpawnsRef = currentSpawns;
    this.cobblemonPatches$cachedFingerprint = fingerprint;
    this.cobblemonPatches$cachedPhaseCount = phaseCount;
    this.cobblemonPatches$hasCachedValue = true;
    return phaseCount;
  }

  @Unique
  private static long cobblemonPatches$computeFingerprint(List<HabitatSpawn> currentSpawns, int spawnCount) {
    long hash = 0x9E3779B97F4A7C15L ^ spawnCount;
    for (int i = 0; i < spawnCount; i++) {
      IntRanges intRanges = currentSpawns.get(i).getPhases();
      if (intRanges == null) {
        hash = hash * 31L + 1L;
        continue;
      }
      List<IntRange> ranges = intRanges.getRanges();
      if (ranges == null) {
        hash = hash * 31L + 2L;
        continue;
      }
      int rangeCount = ranges.size();
      hash = hash * 31L + rangeCount;
      for (int j = 0; j < rangeCount; j++) {
        IntRange range = ranges.get(j);
        hash = hash * 31L + range.getFirst();
        hash = hash * 31L + range.getLast();
      }
    }
    return hash;
  }
}
