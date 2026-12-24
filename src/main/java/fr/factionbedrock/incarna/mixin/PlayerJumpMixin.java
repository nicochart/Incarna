package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class PlayerJumpMixin
{
    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void onJump(CallbackInfo info)
    {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (!player.onClimbable()) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.JUMP, InstantInfo.NOTHING);} //the game also calls this at the bottom of a ladder
    }
}
