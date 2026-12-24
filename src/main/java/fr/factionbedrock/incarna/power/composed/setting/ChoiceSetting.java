package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import net.minecraft.util.ExtraCodecs;

import java.util.List;

//one or several options from a short list. The first one is chosen by default
public class ChoiceSetting extends PowerSetting<List<String>>
{
    private final List<String> options;
    private boolean isSingle = true;

    public ChoiceSetting(String name, String ... options)
    {
        super(name, ExtraCodecs.compactListCodec(Codec.STRING), List.of(options[0]));
        this.options = List.of(options);
    }

    public ChoiceSetting several()
    {
        this.isSingle = false;
        return this;
    }

    public List<String> getOptions() {return options;}
    public boolean isSingle() {return isSingle;}

    @Override public List<String> clean(List<String> values)
    {
        List<String> chosen = options.stream().filter(values::contains).limit(isSingle ? 1 : options.size()).toList();
        return chosen.isEmpty() ? this.getDefaultValue() : chosen;
    }

    public boolean is(PowerPart part, String option) {return part.get(this).contains(option);}
}
