package fr.factionbedrock.incarna.events;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.packet.IncarnaS2CSynchData;
import fr.factionbedrock.incarna.packet.MutationTreeS2CData;
import fr.factionbedrock.incarna.tree.MutationTreeSavedData;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public class IncarnaPlayerEvents
{
    public static void registerPlayerEvents()
    {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
        {
            ServerPlayer player = handler.getPlayer();
            ServerPlayNetworking.send(player, new IncarnaS2CSynchData("sync_nsh_data", Incarna.CONFIG.xpGainMultiplier, Incarna.CONFIG.xpLossMultiplier, Incarna.CONFIG.displayDebugInfoInInfoScreen));
            ServerPlayNetworking.send(player, new MutationTreeS2CData(MutationTreeSavedData.get(server).getTree()));
            PlayerHelper.adaptPlayerProgress(player);
            PlayerHelper.proposeStartingPoint(player);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
        {
            ServerPlayNetworking.send(newPlayer, new IncarnaS2CSynchData("sync_nsh_data", Incarna.CONFIG.xpGainMultiplier, Incarna.CONFIG.xpLossMultiplier, Incarna.CONFIG.displayDebugInfoInInfoScreen));
        });
    }
}
