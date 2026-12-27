package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.registry.ExperienceDeltaReasons;
import fr.factionbedrock.incarna.registry.IncarnaTags;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityDamageMixin
{
    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void onDamage(ServerLevel world, DamageSource damageSource, float amount, CallbackInfoReturnable<Boolean> cir)
    {
        LivingEntity damagedEntity = (LivingEntity)(Object)this;
        Entity attackerEntity = damageSource.getEntity();

        if (damagedEntity instanceof Player damagedPlayer)
        {
            //experience delta
            if (attackerEntity instanceof Player attackerPlayer && attackerPlayer != damagedPlayer && PlayerHelper.arePlayersInSameTeam(damagedPlayer, attackerPlayer))
            {
                PlayerHelper.deltaPlayerIncarnaExperience(attackerPlayer, ExperienceDeltaReasons.FRIENDLY_FIRE);
            }
        }
    }
}
