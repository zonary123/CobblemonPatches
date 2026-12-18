package org.kingpixel.cobblemonpatches.mixins.scoreboard;

import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for {@link ServerScoreboard} to guard against server and client crashes when removing
 * score holders from teams they do not belong to.
 * <p>
 * Cancels at {@link ServerScoreboard#removePlayerFromTeam(String, PlayerTeam)} before
 * {@code super.removePlayerFromTeam} or {@code broadcastAll(ClientboundSetPlayerTeamPacket)}
 * executes, preventing invalid team-removal packets from crashing vanilla clients.
 * </p>
 */
@Mixin(ServerScoreboard.class)
public abstract class ScoreboardMixin extends Scoreboard {

  /**
   * Intercepts removal of a score holder from a team, cancelling before state mutation and
   * packet broadcast if the team is null or the holder is not assigned to that team.
   *
   * @param scoreHolderName The score holder identifier or entity name.
   * @param team            The scoreboard team from which removal is requested.
   * @param ci              The injection callback information.
   */
  @Inject(
      method = "removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V",
      at = @At("HEAD"),
      cancellable = true
  )
  private void cobblemonPatchesGuardRemoveScoreHolderFromTeam(
      String scoreHolderName,
      PlayerTeam team,
      CallbackInfo ci
  ) {
    if (team == null || this.getPlayersTeam(scoreHolderName) != team) {
      ci.cancel();
    }
  }
}
