package fr.factionbedrock.incarna.client.packet;

import fr.factionbedrock.incarna.client.gui.power.PowerValues;
import fr.factionbedrock.incarna.client.gui.tree.MutationTreeScreen;
import fr.factionbedrock.incarna.client.gui.tree.PlayerTreeScreen;
import fr.factionbedrock.incarna.config.ServerLoadedConfig;
import fr.factionbedrock.incarna.mixin.BiomeManagerAccessor;
import fr.factionbedrock.incarna.packet.FunctionListS2CData;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.packet.IncarnaS2CSynchData;
import fr.factionbedrock.incarna.packet.MutationTreeS2CData;
import fr.factionbedrock.incarna.tree.MutationTree;
import fr.factionbedrock.incarna.tree.ServerLoadedTree;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.List;

public class IncarnaClientNetworking
{
    public static void registerClientReceiver()
    {
        ClientPlayNetworking.registerGlobalReceiver(IncarnaS2CSynchData.ID, (payload, context) ->
        {
            if (payload.name().equals("sync_nsh_data"))
            {
                ServerLoadedConfig.storeServerParams(payload.xpGainMultiplier(), payload.xpLossMultiplier(), payload.displayDebugInfoInInfoScreen());
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(MutationTreeS2CData.ID, (payload, context) ->
        {
            ServerLoadedTree.TREE = payload.tree();
            MutationTreeScreen.onTreeReceived();
        });

        ClientPlayNetworking.registerGlobalReceiver(FunctionListS2CData.ID, (payload, context) -> PowerValues.functions = payload.functions());

        ClientPlayNetworking.registerGlobalReceiver(IncarnaData.ID, (payload, context) ->
        {
            if (payload.name().equals("choose_start")) {PlayerTreeScreen.requestOpening(true);}
        });
        ClientTickEvents.END_CLIENT_TICK.register(PlayerTreeScreen::openIfRequested);

        //nothing is kept from the previous world, except what isn't saved in it
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
        {
            ServerLoadedTree.TREE = MutationTree.EMPTY;
            PowerValues.functions = List.of();
            MutationTreeScreen.onJoinWorld(((BiomeManagerAccessor) client.level.getBiomeManager()).incarna$getSeed());
            PlayerTreeScreen.requestOpening(false);
        });
    }
}
