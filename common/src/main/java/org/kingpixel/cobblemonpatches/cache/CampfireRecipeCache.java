package org.kingpixel.cobblemonpatches.cache;

/** Main-thread recipe state for one campfire. */
public final class CampfireRecipeCache {
  public enum Action { CHECK_RECIPE, ADVANCE, SKIP }

  private long fingerprint;
  private boolean startedCooking;
  private Action cachedAction = Action.CHECK_RECIPE;

  public Action beginTick(long fingerprint, boolean lidClosed, int progress, int totalTime) {
    startedCooking = progress > 0;
    if (fingerprint == this.fingerprint) {
      if (cachedAction == Action.SKIP && progress == 0) {
        return Action.SKIP;
      }
      if (cachedAction == Action.ADVANCE && lidClosed && startedCooking && progress + 2 < totalTime) {
        return Action.ADVANCE;
      }
    }
    return Action.CHECK_RECIPE;
  }

  public void endTick(long fingerprint, int progress) {
    this.fingerprint = fingerprint;
    if (progress > 0) {
      cachedAction = Action.ADVANCE;
    } else if (startedCooking) {
      // The first tick after a reload may finish a batch before the cache has seen it cooking.
      cachedAction = Action.CHECK_RECIPE;
    } else {
      cachedAction = Action.SKIP;
    }
  }
}
