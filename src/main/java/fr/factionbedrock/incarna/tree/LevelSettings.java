package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

//Pace of the levels, chosen by the creator (in minutes).
//A level has two gauges, time and actions, that both need the same amount of points. 1 point = 1 second of play
public record LevelSettings(int firstLevel, int increase, int maxLevel)
{
    public static final int MAX_MINUTES = 600;
    public static final int MAX_LEVEL = 100;
    public static final LevelSettings DEFAULT = new LevelSettings(20, 10, 20);

    public static final Codec<LevelSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, MAX_MINUTES).fieldOf("first_level").forGetter(LevelSettings::firstLevel),
            Codec.intRange(0, MAX_MINUTES).fieldOf("increase").forGetter(LevelSettings::increase),
            Codec.intRange(1, MAX_LEVEL).fieldOf("max_level").forGetter(LevelSettings::maxLevel)
    ).apply(instance, LevelSettings::new));

    public LevelSettings withFirstLevel(int firstLevel) {return new LevelSettings(firstLevel, increase, maxLevel);}
    public LevelSettings withIncrease(int increase) {return new LevelSettings(firstLevel, increase, maxLevel);}
    public LevelSettings withMaxLevel(int maxLevel) {return new LevelSettings(firstLevel, increase, maxLevel);}

    //points needed in each gauge to go from this level to the next one
    public int getNeed(int level) {return 60 * (firstLevel + increase * (level - 1));}

    //shortest play time between two levels, in seconds
    public int getTimeBetween(int level, int nextLevel)
    {
        int time = 0;
        for (int i = level; i < nextLevel; i++) {time += this.getNeed(i);}
        return time;
    }
}
