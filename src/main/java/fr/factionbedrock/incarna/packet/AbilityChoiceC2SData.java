package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

//sent when a player chooses what the ability key does. id : the one of a mutation, or 0 for the ability of a species
public record AbilityChoiceC2SData(int id) implements CustomPacketPayload
{
    public static final Type<AbilityChoiceC2SData> ID = new Type<>(Incarna.id("c2s_ability_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AbilityChoiceC2SData> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AbilityChoiceC2SData::id, AbilityChoiceC2SData::new);

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
