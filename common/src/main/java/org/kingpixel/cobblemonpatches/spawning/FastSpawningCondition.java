package org.kingpixel.cobblemonpatches.spawning;

import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;

/**
 * Duck interface implemented by SpawningConditionMixin to allow subclass mixins to invoke
 * base SpawningCondition.fits() logic without synthetic generic bridge methods or CallbackInfo.
 */
public interface FastSpawningCondition {

  boolean cobblemonPatches$baseFits(SpawnablePosition spawnablePosition);
}
