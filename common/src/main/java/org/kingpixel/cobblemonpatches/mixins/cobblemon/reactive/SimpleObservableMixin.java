package org.kingpixel.cobblemonpatches.mixins.cobblemon.reactive;

import com.cobblemon.mod.common.api.PrioritizedList;
import com.cobblemon.mod.common.api.reactive.ObservableSubscription;
import com.cobblemon.mod.common.api.reactive.SimpleObservable;
import org.kingpixel.cobblemonpatches.reactive.ObservableSubscriptionsAccess;
import org.kingpixel.cobblemonpatches.reactive.PrioritizedListSnapshot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Eliminates CallbackInfo, ArrayList, SingletonList, and Iterator allocations in
 * SimpleObservable.emit() by iterating the copy-on-write snapshot array maintained on PrioritizedList.
 */
@Mixin(value = SimpleObservable.class, remap = false)
public abstract class SimpleObservableMixin<T> implements ObservableSubscriptionsAccess {

  @Shadow
  @Final
  private PrioritizedList<ObservableSubscription<T>> subscriptions;

  @Override
  public Object[] cobblemonPatches$getSubscriptionSnapshot() {
    return ((PrioritizedListSnapshot) this.subscriptions).cobblemonPatches$getSnapshot();
  }

  /**
   * @author CobblemonPatches
   * @reason Zero-allocation replacement for SimpleObservable.emit() avoiding CallbackInfo and
   *         per-emit collection copies on every Cobblemon event dispatch.
   */
  @Overwrite
  @SuppressWarnings("unchecked")
  public void emit(T... values) {
    Object[] snapshot = cobblemonPatches$getSubscriptionSnapshot();
    int subCount = snapshot.length;
    if (subCount == 0) {
      return;
    }

    for (int i = 0; i < values.length; i++) {
      T value = values[i];
      for (int j = 0; j < subCount; j++) {
        ((ObservableSubscription<T>) snapshot[j]).handle(value);
      }
      if (i + 1 < values.length) {
        snapshot = cobblemonPatches$getSubscriptionSnapshot();
        subCount = snapshot.length;
      }
    }
  }
}
