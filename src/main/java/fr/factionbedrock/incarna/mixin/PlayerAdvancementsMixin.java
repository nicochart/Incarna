package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.registry.ExperienceDeltaReasons;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
public class PlayerAdvancementsMixin
{
    @Shadow private ServerPlayer player;

    //only the advancements announced in the chat, not the hidden ones (recipes...)
    @Inject(at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/AdvancementRewards;grant(Lnet/minecraft/server/level/ServerPlayer;)V"), method = "award")
    private void onAdvancementDone(AdvancementHolder advancement, String criterion, CallbackInfoReturnable<Boolean> cir)
    {
        if (advancement.value().display().filter(DisplayInfo::announceToChat).isPresent())
        {
            PlayerHelper.deltaPlayerIncarnaExperience(player, ExperienceDeltaReasons.ADVANCEMENT);
        }
    }
}
