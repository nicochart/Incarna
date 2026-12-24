package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;

public class TextSetting extends PowerSetting<String>
{
    private final int maxLength;

    public TextSetting(String name, int maxLength)
    {
        super(name, Codec.STRING, "");
        this.maxLength = maxLength;
    }

    public int getMaxLength() {return maxLength;}

    @Override public String clean(String value) {return value.strip().substring(0, Math.min(value.strip().length(), maxLength));}
    @Override public boolean isFilled(String value) {return !value.isEmpty();}
}
