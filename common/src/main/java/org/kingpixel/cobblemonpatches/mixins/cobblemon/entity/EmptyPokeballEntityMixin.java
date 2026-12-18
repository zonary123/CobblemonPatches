package org.kingpixel.cobblemonpatches.mixins.cobblemon.entity;

import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin into {@link EmptyPokeBallEntity} to prevent {@link NullPointerException} and
 * {@link ClassCastException} crashes during Pokeball capture collisions if the throwing owner
 * disconnected or is not a LivingEntity, while releasing any locked capturing Pokemon cleanly.
 */
@Mixin(value = EmptyPokeBallEntity.class, remap = false)
public abstract class EmptyPokeballEntityMixin extends ThrowableItemProjectile {

  @Shadow private PokemonEntity capturingPokemon;
  @Shadow @Final private CompletableFuture<Boolean> captureFuture;

  protected EmptyPokeballEntityMixin(
      EntityType<? extends ThrowableItemProjectile> entityType,
      double d,
      double e,
      double f,
      Level world
  ) {
    super(entityType, d, e, f, world);
  }

  /**
   * Guards beginCapture execution to ensure the throwing owner entity is a valid LivingEntity,
   * restoring visibility/busy-lock state on any locked Pokemon and discarding the ball safely.
   */
  @Inject(method = "beginCapture", at = @At("HEAD"), cancellable = true, remap = false)
  private void guardBeginCapture(CallbackInfo ci) {
    if (this.capturingPokemon == null || !(this.getOwner() instanceof LivingEntity)) {
      PokemonEntity target = this.capturingPokemon;
      if (target != null && !target.isRemoved()) {
        target.setInvisible(false);
        target.setSilent(false);
        target.setBeamMode(0);
        target.setPhasingTargetId(-1);
        target.getBusyLocks().remove(this);
      }
      if (this.captureFuture != null && !this.captureFuture.isDone()) {
        this.captureFuture.complete(false);
      }
      if (!this.isRemoved()) {
        this.discard();
      }
      ci.cancel();
    }
  }
}
