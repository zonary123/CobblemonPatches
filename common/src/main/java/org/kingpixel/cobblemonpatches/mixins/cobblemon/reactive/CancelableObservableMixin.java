package org.kingpixel.cobblemonpatches.mixins.cobblemon.reactive;

import com.cobblemon.mod.common.api.events.Cancelable;
import com.cobblemon.mod.common.api.reactive.CancelableObservable;
import com.cobblemon.mod.common.api.reactive.ObservableSubscription;
import org.kingpixel.cobblemonpatches.reactive.ObservableSubscriptionsAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Eliminates CallbackInfo, ArrayList, SingletonList, and Iterator allocations in
 * CancelableObservable.emit() while preserving early termination on canceled events.
 */
@Mixin(value = CancelableObservable.class, remap = false)
public abstract class CancelableObservableMixin<T extends Cancelable> {

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for CancelableObservable.emit() avoiding CallbackInfo and
   *         per-emit collection copies on cancelable event dispatches.
   */
  @Overwrite
  @SuppressWarnings("unchecked")
  public void emit(T... values) {
    ObservableSubscriptionsAccess access = (ObservableSubscriptionsAccess) this;
    Object[] snapshot = access.cobblemonPatches$getSubscriptionSnapshot();
    int subCount = snapshot.length;
    if (subCount == 0) {
      return;
    }

    for (int i = 0; i < values.length; i++) {
      T value = values[i];
      for (int j = 0; j < subCount; j++) {
        ((ObservableSubscription<T>) snapshot[j]).handle(value);
        if (value.isCanceled()) {
          break;
        }
      }
      if (i + 1 < values.length) {
        snapshot = access.cobblemonPatches$getSubscriptionSnapshot();
        subCount = snapshot.length;
      }
    }
  }
}
