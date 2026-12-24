package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import net.minecraft.resources.Identifier;

import java.util.List;

//powers : names from IncarnaPowers. Can be empty, or contain several powers (a bonus and its malus for example)
//composedPowers : ids of the ones that are ticked in the list of the tree
public record Mutation(int id, String name, Identifier icon, List<String> powers, int ranks, List<Integer> composedPowers)
{
    public static final int MAX_RANKS = 3;

    public static final Codec<Mutation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Mutation::id),
            Codec.STRING.fieldOf("name").forGetter(Mutation::name),
            Identifier.CODEC.fieldOf("icon").forGetter(Mutation::icon),
            Codec.STRING.listOf().fieldOf("powers").forGetter(Mutation::powers),
            Codec.intRange(1, MAX_RANKS).optionalFieldOf("ranks", 1).forGetter(Mutation::ranks),
            Codec.INT.listOf().lenientOptionalFieldOf("composed_powers", List.of()).forGetter(Mutation::composedPowers)
    ).apply(instance, Mutation::new));

    public Mutation(int id, String name, Identifier icon, List<String> powers) {this(id, name, icon, powers, 1, List.of());}

    public Mutation withName(String name) {return new Mutation(id, name, icon, powers, ranks, composedPowers);}
    public Mutation withIcon(Identifier icon) {return new Mutation(id, name, icon, powers, ranks, composedPowers);}
    public Mutation withPowers(List<String> powers) {return new Mutation(id, name, icon, powers, ranks, composedPowers);}
    public Mutation withRanks(int ranks) {return new Mutation(id, name, icon, powers, ranks, composedPowers);}
    public Mutation withComposedPowers(List<Integer> composedPowers) {return new Mutation(id, name, icon, powers, ranks, composedPowers);}

    //ranks are useless if none of the powers gets stronger
    public boolean canHaveRanks() {return powers.stream().anyMatch(IncarnaPowers::hasRanks);}
    public int getMaxRank() {return this.canHaveRanks() ? ranks : 1;}
}
