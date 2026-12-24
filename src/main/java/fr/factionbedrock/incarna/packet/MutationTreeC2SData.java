package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

//sent when a creator saves the tree
public record MutationTreeC2SData(MutationTree tree) implements CustomPacketPayload
{
    public static final Type<MutationTreeC2SData> ID = new Type<>(Incarna.id("c2s_mutation_tree"));

    //a tree takes about 7 times more space once it is read. The usual limit of the game is too low for a big one
    private static final long MAX_READ_SIZE = 8L * IncarnaNetworking.MAX_TREE_SIZE;

    public static final StreamCodec<RegistryFriendlyByteBuf, MutationTreeC2SData> CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodec(MutationTree.CODEC, () -> NbtAccounter.create(MAX_READ_SIZE)), MutationTreeC2SData::tree,
            MutationTreeC2SData::new);

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
