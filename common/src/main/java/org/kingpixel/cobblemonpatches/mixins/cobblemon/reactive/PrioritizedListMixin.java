package org.kingpixel.cobblemonpatches.mixins.cobblemon.reactive;

import com.cobblemon.mod.common.api.PrioritizedList;
import java.util.ArrayList;
import org.kingpixel.cobblemonpatches.reactive.PrioritizedListSnapshot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Maintains an immutable copy-on-write Object[] snapshot on PrioritizedList updated only on
 * reorder() and clear(), enabling zero-allocation re-entrant iteration in observables.
 */
@Mixin(value = PrioritizedList.class, remap = false)
public abstract class PrioritizedListMixin<T> implements PrioritizedListSnapshot {

  @Unique
  private static final Object[] cobblemonPatches$EMPTY_SNAPSHOT = new Object[0];

  @Shadow
  @Final
  private ArrayList<T> ordered;

  @Unique
  private volatile Object[] cobblemonPatches$snapshot = cobblemonPatches$EMPTY_SNAPSHOT;

  @Inject(method = "reorder", at = @At("TAIL"))
  private void cobblemonPatches$updateSnapshotOnReorder(CallbackInfo ci) {
    this.cobblemonPatches$snapshot = this.ordered.isEmpty()
        ? cobblemonPatches$EMPTY_SNAPSHOT
        : this.ordered.toArray();
  }

  @Inject(method = "clear", at = @At("TAIL"))
  private void cobblemonPatches$clearSnapshot(CallbackInfo ci) {
    this.cobblemonPatches$snapshot = cobblemonPatches$EMPTY_SNAPSHOT;
  }

  @Override
  public Object[] cobblemonPatches$getSnapshot() {
    return this.cobblemonPatches$snapshot;
  }
}
