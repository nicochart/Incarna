package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

//sent when a player takes a starting point or a mutation. pathId : 0 if there is no path to take.
//rank and lostLevels : what the player has been told, the server refuses if it finds something else
public record MutationChoiceC2SData(int id, int rank, int pathId, int lostLevels) implements CustomPacketPayload
{
    public static final Type<MutationChoiceC2SData> ID = new Type<>(Incarna.id("c2s_mutation_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MutationChoiceC2SData> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MutationChoiceC2SData::id,
            ByteBufCodecs.VAR_INT, MutationChoiceC2SData::rank,
            ByteBufCodecs.VAR_INT, MutationChoiceC2SData::pathId,
            ByteBufCodecs.VAR_INT, MutationChoiceC2SData::lostLevels,
            MutationChoiceC2SData::new);

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
