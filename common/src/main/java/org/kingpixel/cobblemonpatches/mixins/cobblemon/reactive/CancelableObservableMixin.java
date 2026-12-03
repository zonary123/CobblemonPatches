package org.kingpixel.cobblemonpatches.mixins.cobblemon.reactive;

import com.cobblemon.mod.common.api.events.Cancelable;
import com.cobblemon.mod.common.api.reactive.CancelableObservable;
import com.cobblemon.mod.common.api.reactive.EventObservable;
import com.cobblemon.mod.common.api.reactive.ObservableSubscription;
import org.kingpixel.cobblemonpatches.util.PrioritizedListSnapshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates per-emit ArrayList, SingletonList, and Iterator allocations in CancelableObservable.emit()
 * while preserving early termination on canceled events and re-entrant snapshot semantics.
 */
@Mixin(value = CancelableObservable.class, remap = false)
public abstract class CancelableObservableMixin<T extends Cancelable> extends EventObservable<T> {

  @SuppressWarnings("unchecked")
  @Inject(
      method = "emit([Lcom/cobblemon/mod/common/api/events/Cancelable;)V",
      at = @At("HEAD"),
      cancellable = true
  )
  private void cobblemonPatches$zeroAllocCancelableEmit(T[] values, CallbackInfo ci) {
    Object[] snapshot = ((PrioritizedListSnapshot) this.getSubscriptions()).cobblemonPatches$getSnapshot();
    int subCount = snapshot.length;
    if (subCount == 0) {
      ci.cancel();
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
        snapshot = ((PrioritizedListSnapshot) this.getSubscriptions()).cobblemonPatches$getSnapshot();
        subCount = snapshot.length;
      }
    }
    ci.cancel();
  }
}
