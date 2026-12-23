package fr.factionbedrock.incarna.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.factionbedrock.incarna.registry.ExperienceDeltaReasons;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ExperienceOrb.class)
public class ExperienceOrbMixin
{
    //the experience used by Mending counts too. What remains is counted in PlayerExperienceMixin
    @ModifyExpressionValue(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;repairPlayerItems(Lnet/minecraft/server/level/ServerPlayer;I)I"))
    private int onRepairItems(int remaining, Player player)
    {
        int used = ((ExperienceOrb) (Object) this).getValue() - remaining;
        if (used > 0) {PlayerHelper.deltaPlayerIncarnaExperience(player, ExperienceDeltaReasons.MINECRAFT_EXPERIENCE, used);}
        return remaining;
    }
}
