package fr.factionbedrock.incarna.packet;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

//the mcfunctions of the world : only the server knows them. Sent to a player who is composing a power
public record FunctionListS2CData(List<Identifier> functions) implements CustomPacketPayload
{
    public static final Type<FunctionListS2CData> ID = new Type<>(Incarna.id("s2c_function_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FunctionListS2CData> CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), FunctionListS2CData::functions,
            FunctionListS2CData::new);

    public static FunctionListS2CData create(MinecraftServer server)
    {
        List<Identifier> functions = new ArrayList<>();
        server.getFunctions().getFunctionNames().forEach(functions::add);
        return new FunctionListS2CData(functions);
    }

    @Override public Type<? extends CustomPacketPayload> type() {return ID;}
}
