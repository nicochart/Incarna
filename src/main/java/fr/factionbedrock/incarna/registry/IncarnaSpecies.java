package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.choice.IncarnaSpecie;

import java.util.LinkedHashMap;

public class IncarnaSpecies
{
    public static int MAX_INDEX = 0;
    public static LinkedHashMap<Integer, IncarnaSpecie> SPECIES_INDEXES = new LinkedHashMap<Integer, IncarnaSpecie>();
    public static LinkedHashMap<String, IncarnaSpecie> SPECIES_NAMES = new LinkedHashMap<String, IncarnaSpecie>();
    public static IncarnaSpecie DEFAULT = new  IncarnaSpecie(0, "default");
    public static IncarnaSpecie ELF = new  IncarnaSpecie(1, "elf");
    public static IncarnaSpecie DRAGON_BORN = new  IncarnaSpecie(2, "dragon_born");
    public static IncarnaSpecie TIDE_BORN = new  IncarnaSpecie(3, "tide_born");
    public static IncarnaSpecie FALLEN_ANGEL = new  IncarnaSpecie(4, "fallen_angel");
    public static IncarnaSpecie NETHERIAN = new  IncarnaSpecie(5, "netherian");
    public static IncarnaSpecie ORC = new  IncarnaSpecie(6, "orc");
    public static IncarnaSpecie END_HYBRID = new  IncarnaSpecie(7, "end_hybrid");
    public static IncarnaSpecie ENDERIAN = new  IncarnaSpecie(8, "enderian");
    public static IncarnaSpecie VOID_BORN = new  IncarnaSpecie(9, "void_born");
    public static IncarnaSpecie SHADOW_BORN = new  IncarnaSpecie(10, "shadow_born");
    public static IncarnaSpecie AERIAN = new  IncarnaSpecie(11, "aerian");
    public static IncarnaSpecie LUNAR_ELF = new  IncarnaSpecie(12, "lunar_elf");
    public static IncarnaSpecie VOLUCITE_SERVANT = new  IncarnaSpecie(13, "volucite_servant");
}
