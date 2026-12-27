package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.registry.IncarnaAttachments;
import fr.factionbedrock.incarna.tree.MutationTreeSavedData;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class IncarnaNetworking
{
    public static final int MAX_TREE_SIZE = 4000000; //bytes. A mutation is around 150 bytes, a composed power around 400

    public static void registerData()
    {
        PayloadTypeRegistry.serverboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaData.ID, IncarnaData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IncarnaS2CSynchData.ID, IncarnaS2CSynchData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MutationChoiceC2SData.ID, MutationChoiceC2SData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AbilityChoiceC2SData.ID, AbilityChoiceC2SData.CODEC);
        PayloadTypeRegistry.clientboundPlay().registerLarge(MutationTreeS2CData.ID, MutationTreeS2CData.CODEC, MAX_TREE_SIZE);
        PayloadTypeRegistry.clientboundPlay().registerLarge(FunctionListS2CData.ID, FunctionListS2CData.CODEC, MAX_TREE_SIZE);
        PayloadTypeRegistry.serverboundPlay().registerLarge(MutationTreeC2SData.ID, MutationTreeC2SData.CODEC, MAX_TREE_SIZE);
    }

    public static void registerServerReceiver()
    {
        ServerPlayNetworking.registerGlobalReceiver(IncarnaData.ID, (payload, context) ->
        {
            ServerPlayer player = context.player();
            if (payload.name().equals("ability_use"))
            {
                if (PlayerHelper.canUseAbility(player)) {PlayerHelper.onPlayerUseAbility(player);}
            }
            else if (PlayerHelper.canEditMutationTree(player))
            {
                if (payload.name().equals("gain_level")) {PlayerHelper.givePlayerLevel(player);}
                else if (payload.name().equals("restart")) {PlayerHelper.resetPlayerProgress(player);}
                else if (payload.name().equals("list_functions")) {ServerPlayNetworking.send(player, FunctionListS2CData.create(context.server()));}
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(MutationChoiceC2SData.ID, (payload, context) -> PlayerHelper.onPlayerChooseMutation(context.player(), payload));

        ServerPlayNetworking.registerGlobalReceiver(AbilityChoiceC2SData.ID, (payload, context) -> context.player().setAttached(IncarnaAttachments.CHOSEN_ABILITY, payload.id()));

        ServerPlayNetworking.registerGlobalReceiver(MutationTreeC2SData.ID, (payload, context) ->
        {
            if (PlayerHelper.canEditMutationTree(context.player()))
            {
                boolean hadStarts = !PlayerHelper.getMutationTree(context.player()).getStarts().isEmpty();
                MutationTreeSavedData.get(context.server()).setTree(payload.tree());
                context.server().getDataStorage().scheduleSave(); //there is no autosave while the editor pauses the game
                for (ServerPlayer player : PlayerLookup.all(context.server()))
                {
                    ServerPlayNetworking.send(player, new MutationTreeS2CData(payload.tree()));
                    PlayerHelper.adaptPlayerProgress(player);
                    if (!hadStarts && player != context.player()) {PlayerHelper.proposeStartingPoint(player);}
                }
            }
            else {context.player().sendSystemMessage(Component.translatable("message." + Incarna.MOD_ID + ".tree_not_saved").withStyle(ChatFormatting.RED));}
        });
    }
}
