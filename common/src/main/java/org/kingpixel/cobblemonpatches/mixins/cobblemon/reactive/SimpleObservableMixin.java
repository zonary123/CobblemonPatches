package org.kingpixel.cobblemonpatches.mixins.cobblemon.reactive;

import com.cobblemon.mod.common.api.PrioritizedList;
import com.cobblemon.mod.common.api.reactive.ObservableSubscription;
import com.cobblemon.mod.common.api.reactive.SimpleObservable;
import org.kingpixel.cobblemonpatches.util.PrioritizedListSnapshot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates per-emit ArrayList, SingletonList, and Iterator allocations in SimpleObservable.emit()
 * by iterating the copy-on-write snapshot array maintained on PrioritizedList.
 */
@Mixin(value = SimpleObservable.class, remap = false)
public abstract class SimpleObservableMixin<T> {

  @Shadow
  @Final
  private PrioritizedList<ObservableSubscription<T>> subscriptions;

  @SuppressWarnings("unchecked")
  @Inject(method = "emit", at = @At("HEAD"), cancellable = true)
  private void cobblemonPatches$zeroAllocEmit(T[] values, CallbackInfo ci) {
    Object[] snapshot = ((PrioritizedListSnapshot) this.subscriptions).cobblemonPatches$getSnapshot();
    int subCount = snapshot.length;
    if (subCount == 0) {
      ci.cancel();
      return;
    }

    for (int i = 0; i < values.length; i++) {
      T value = values[i];
      for (int j = 0; j < subCount; j++) {
        ((ObservableSubscription<T>) snapshot[j]).handle(value);
      }
      if (i + 1 < values.length) {
        snapshot = ((PrioritizedListSnapshot) this.subscriptions).cobblemonPatches$getSnapshot();
        subCount = snapshot.length;
      }
    }
    ci.cancel();
  }
}
