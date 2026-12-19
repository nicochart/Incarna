package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class IncarnaNetworking
{

    public static void registerData()
    {
        PayloadTypeRegistry.serverboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
    }

    public static void registerServerReceiver()
    {
        ServerPlayNetworking.registerGlobalReceiver(IncarnaData.ID, (payload, context) ->
        {
            if (payload.name().equals("ability_use"))
            {
                PlayerHelper.onPlayerUseAbility(context.player());
            }
        });
    }
}
