package fr.factionbedrock.incarna.power.composed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

//A condition, an instant or an effect, with what the creator has chosen. inverted : only for the conditions.
//values : setting name -> value. What still has its default value isn't in it, so two identical parts are always equal
public record PowerPart(PartType type, boolean inverted, Map<String, Object> values)
{
    public static Codec<PowerPart> codec(Function<String, @Nullable PartType> types)
    {
        return Codec.STRING.partialDispatch("type", part -> DataResult.success(part.type().getName()), name ->
        {
            PartType type = types.apply(name);
            return type == null ? DataResult.error(() -> "Unknown part : " + name) : DataResult.success(type.getCodec());
        });
    }

    @SuppressWarnings("unchecked")
    public <T> T get(PowerSetting<T> setting) {return (T) values.getOrDefault(setting.getName(), setting.getDefaultValue());}

    public <T> PowerPart with(PowerSetting<T> setting, T value)
    {
        Map<String, Object> newValues = new HashMap<>(values);
        T cleanValue = setting.clean(value);
        if (cleanValue.equals(setting.getDefaultValue())) {newValues.remove(setting.getName());}
        else {newValues.put(setting.getName(), cleanValue);}
        return new PowerPart(type, inverted, Map.copyOf(newValues));
    }

    public PowerPart withInverted(boolean inverted) {return new PowerPart(type, inverted, values);}

    //false if something must still be chosen
    public boolean isComplete() {return type.getSettings().stream().allMatch(this::isFilled);}
    public <T> boolean isFilled(PowerSetting<T> setting) {return setting.isFilled(this.get(setting));}
}
