package fr.factionbedrock.incarna.power.composed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

//One field for each setting. A setting that can't be read gets its default value back
public class PowerPartCodec extends MapCodec<PowerPart>
{
    private static final String INVERTED = "not";

    private final PartType type;

    public PowerPartCodec(PartType type) {this.type = type;}

    @Override public <T> Stream<T> keys(DynamicOps<T> ops)
    {
        return Stream.concat(Stream.of(INVERTED), type.getSettings().stream().map(PowerSetting::getName)).map(ops::createString);
    }

    @Override public <T> DataResult<PowerPart> decode(DynamicOps<T> ops, MapLike<T> input)
    {
        T inverted = input.get(INVERTED);
        PowerPart part = type.create().withInverted(inverted != null && Codec.BOOL.parse(ops, inverted).result().orElse(false));
        for (PowerSetting<?> setting : type.getSettings()) {part = read(part, setting, ops, input.get(setting.getName()));}
        return DataResult.success(part);
    }

    private static <S, T> PowerPart read(PowerPart part, PowerSetting<S> setting, DynamicOps<T> ops, @Nullable T field)
    {
        return field == null ? part : setting.getCodec().parse(ops, field).result().map(value -> part.with(setting, value)).orElse(part);
    }

    @Override public <T> RecordBuilder<T> encode(PowerPart part, DynamicOps<T> ops, RecordBuilder<T> builder)
    {
        if (part.inverted()) {builder = builder.add(INVERTED, ops.createBoolean(true));}
        for (PowerSetting<?> setting : type.getSettings())
        {
            if (part.values().containsKey(setting.getName())) {builder = write(part, setting, ops, builder);}
        }
        return builder;
    }

    private static <S, T> RecordBuilder<T> write(PowerPart part, PowerSetting<S> setting, DynamicOps<T> ops, RecordBuilder<T> builder)
    {
        return builder.add(setting.getName(), part.get(setting), setting.getCodec());
    }
}
