package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.registry.ExperienceDeltaReasons;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class PlayerExperienceMixin
{
    @Inject(at = @At("HEAD"), method = "giveExperiencePoints")
    private void onGainExperience(int amount, CallbackInfo info)
    {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (amount > 0) {PlayerHelper.deltaPlayerIncarnaExperience(player, ExperienceDeltaReasons.MINECRAFT_EXPERIENCE, amount);}
    }
}
