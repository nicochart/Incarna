package fr.factionbedrock.incarna.event;

import fr.factionbedrock.incarna.power.IncarnaPower;
import fr.factionbedrock.incarna.power.ItemUseRestrictionPower;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

public class PlayerEvents
{
    public static void registerUseItemCallback()
    {
        UseItemCallback.EVENT.register((player, world, hand) ->
        {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isCreative() || player.isSpectator()) {return InteractionResult.PASS;}
            boolean canUse = true;
            for (IncarnaPower power : PlayerHelper.getAllPowersFrom(player).keySet())
            {
                if (power instanceof ItemUseRestrictionPower itemRestrictionPower)
                {
                    if (!itemRestrictionPower.canUse(stack)) {canUse = false;}
                }
            }

            if (!canUse) {return InteractionResult.FAIL;}
            return InteractionResult.PASS;
        });
    }
}
