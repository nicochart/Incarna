package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;

public class ColorSetting extends PowerSetting<Integer>
{
    public ColorSetting(String name, int defaultValue) {super(name, Codec.INT, defaultValue);}

    @Override public Integer clean(Integer value) {return value & 0xFFFFFF;}
}
