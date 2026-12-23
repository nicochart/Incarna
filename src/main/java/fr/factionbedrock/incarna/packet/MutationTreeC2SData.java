package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

//sent when a creator saves the tree
public record MutationTreeC2SData(MutationTree tree) implements CustomPacketPayload
{
    public static final Type<MutationTreeC2SData> ID = new Type<>(Incarna.id("c2s_mutation_tree"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MutationTreeC2SData> CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodec(MutationTree.CODEC), MutationTreeC2SData::tree,
            MutationTreeC2SData::new);

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
