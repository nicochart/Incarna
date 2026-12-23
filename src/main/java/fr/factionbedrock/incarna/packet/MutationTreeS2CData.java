package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

//sent when joining, and each time the tree of the world changes
public record MutationTreeS2CData(MutationTree tree) implements CustomPacketPayload
{
    public static final Type<MutationTreeS2CData> ID = new Type<>(Incarna.id("s2c_mutation_tree"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MutationTreeS2CData> CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecTrusted(MutationTree.CODEC), MutationTreeS2CData::tree,
            MutationTreeS2CData::new);

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
