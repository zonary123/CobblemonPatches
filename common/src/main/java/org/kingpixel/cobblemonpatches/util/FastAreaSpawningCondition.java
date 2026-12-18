package org.kingpixel.cobblemonpatches.util;

import com.cobblemon.mod.common.api.spawning.position.AreaSpawnablePosition;

/**
 * Duck interface implemented by AreaTypeSpawningConditionMixin to allow subclass mixins to invoke
 * AreaTypeSpawningCondition.fits() logic without synthetic generic bridge methods or CallbackInfo.
 */
public interface FastAreaSpawningCondition {

  boolean cobblemonPatches$areaFits(AreaSpawnablePosition spawnablePosition);
}
