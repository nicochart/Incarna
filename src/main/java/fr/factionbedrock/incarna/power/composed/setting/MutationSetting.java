package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;

import java.util.List;

//ids of other mutations of the tree
public class MutationSetting extends PowerSetting<List<Integer>>
{
    public MutationSetting(String name) {super(name, Codec.INT.listOf(), List.of());}

    @Override public List<Integer> clean(List<Integer> values) {return values.stream().distinct().sorted().toList();}
    @Override public boolean isFilled(List<Integer> values) {return !values.isEmpty();}
}
