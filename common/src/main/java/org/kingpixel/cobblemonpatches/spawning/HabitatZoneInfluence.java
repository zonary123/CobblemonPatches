package org.kingpixel.cobblemonpatches.spawning;

import com.cobblemon.mod.common.api.spawning.influence.ConditionalSpawningZoneInfluence;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity;

/**
 * Spatial {@link ConditionalSpawningZoneInfluence} bound to a live {@link HabitatBlockEntity}
 * and its computed influential range for the current spawner.
 */
public final class HabitatZoneInfluence implements ConditionalSpawningZoneInfluence {

  private final HabitatBlockEntity habitat;
  private final double rangeSq;

  public HabitatZoneInfluence(HabitatBlockEntity habitat, int range) {
    this.habitat = habitat;
    long rangeLong = range;
    this.rangeSq = (double) (rangeLong * rangeLong);
  }

  @Override
  public HabitatBlockEntity getInfluence() {
    return this.habitat;
  }

  @Override
  public boolean appliesTo(SpawnablePosition spawnablePosition) {
    return spawnablePosition.getPosition().distSqr(this.habitat.getBlockPos()) <= this.rangeSq;
  }
}
