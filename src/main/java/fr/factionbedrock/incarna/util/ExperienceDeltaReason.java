package fr.factionbedrock.incarna.util;

//points added to each gauge of the current level, 1 point = 1 second (see LevelSettings)
public record ExperienceDeltaReason(int time, int actions) {}