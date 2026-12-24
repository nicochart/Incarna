package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerLandMixin
{
    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void onLand(double fallDistance, float damageModifier, DamageSource damageSource, CallbackInfoReturnable<Boolean> cir)
    {
        if ((Object) this instanceof ServerPlayer player) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.LAND, InstantInfo.ofFall(fallDistance));}
    }
}
