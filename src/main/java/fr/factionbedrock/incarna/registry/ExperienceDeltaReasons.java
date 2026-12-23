package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.util.ExperienceDeltaReason;

public class ExperienceDeltaReasons
{
    public static ExperienceDeltaReason TIME = new ExperienceDeltaReason(1, 0);

    public static ExperienceDeltaReason MINECRAFT_EXPERIENCE = new ExperienceDeltaReason(0, 5); //for each point
    public static ExperienceDeltaReason NEW_BIOME = new ExperienceDeltaReason(0, 60);
    public static ExperienceDeltaReason ADVANCEMENT = new ExperienceDeltaReason(0, 120);
    public static ExperienceDeltaReason NON_ALLY_PLAYER_KILL = new ExperienceDeltaReason(0, 600);
    public static ExperienceDeltaReason BOSS_KILL = new ExperienceDeltaReason(0, 3600);

    public static ExperienceDeltaReason FRIENDLY_FIRE = new ExperienceDeltaReason(0, -20);
    public static ExperienceDeltaReason ALLY_PLAYER_KILL = new ExperienceDeltaReason(-3600, -3600);
    public static ExperienceDeltaReason DEATH = new ExperienceDeltaReason(-600, -600);

    public static ExperienceDeltaReason EXPERIENCE_CRYSTAL_CONSUME = new ExperienceDeltaReason(1800, 1800);
}
