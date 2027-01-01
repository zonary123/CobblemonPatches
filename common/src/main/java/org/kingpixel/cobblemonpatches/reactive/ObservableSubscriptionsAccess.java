package org.kingpixel.cobblemonpatches.reactive;

/**
 * Duck interface implemented by {@code SimpleObservableMixin} to allow subclass mixins
 * (such as {@code CancelableObservableMixin}) to read the copy-on-write subscription snapshot
 * without shadowing superclass methods or generating generic bridge methods.
 */
public interface ObservableSubscriptionsAccess {

  Object[] cobblemonPatches$getSubscriptionSnapshot();
}
