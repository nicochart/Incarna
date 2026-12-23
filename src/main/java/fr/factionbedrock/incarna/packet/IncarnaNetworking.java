package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.tree.MutationTreeSavedData;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class IncarnaNetworking
{
    private static final int MAX_TREE_SIZE = 1000000; //bytes. A mutation is around 150 bytes

    public static void registerData()
    {
        PayloadTypeRegistry.serverboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
        PayloadTypeRegistry.clientboundPlay().registerLarge(MutationTreeS2CData.ID, MutationTreeS2CData.CODEC, MAX_TREE_SIZE);
        PayloadTypeRegistry.serverboundPlay().registerLarge(MutationTreeC2SData.ID, MutationTreeC2SData.CODEC, MAX_TREE_SIZE);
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

        ServerPlayNetworking.registerGlobalReceiver(MutationTreeC2SData.ID, (payload, context) ->
        {
            if (PlayerHelper.canEditMutationTree(context.player()))
            {
                MutationTreeSavedData.get(context.server()).setTree(payload.tree());
                context.server().getDataStorage().scheduleSave(); //there is no autosave while the editor pauses the game
                PlayerLookup.all(context.server()).forEach(player -> ServerPlayNetworking.send(player, new MutationTreeS2CData(payload.tree())));
            }
        });
    }
}
