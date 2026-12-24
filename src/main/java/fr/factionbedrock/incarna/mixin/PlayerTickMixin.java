package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.power.AttributeModifierPower;
import fr.factionbedrock.incarna.power.IncarnaPower;
import fr.factionbedrock.incarna.power.IncarnaTickablePower;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(ServerPlayer.class)
public class PlayerTickMixin
{
    @Inject(at = @At("RETURN"), method = "tick")
    private void onTick(CallbackInfo info)
    {
        ServerPlayer player = (ServerPlayer) (Object) this;

        if (player.tickCount % 20 == 0) {PlayerHelper.updatePlayerExperience(player);}

        Map<IncarnaPower, Integer> powers = PlayerHelper.getAllPowersFrom(player);
        PlayerHelper.removeLostPowers(player, powers);
        powers.forEach((power, level) ->
        {
            if (power instanceof IncarnaTickablePower tickablePower)
            {
                tickablePower.tryTick(player, player.level().getGameTime(), level);
            }

            if (power instanceof AttributeModifierPower modifierPower)
            {
                modifierPower.updatePlayerAttributeModifier(player, level);
            }
        });
        PlayerComposedPowers.of(player).tick();
    }
}
