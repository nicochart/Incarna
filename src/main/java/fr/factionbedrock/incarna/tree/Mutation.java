package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import net.minecraft.resources.Identifier;

import java.util.List;

//Made once in the list of the tree, then ticked in as many groups as needed.
//text : what the players read. If it is empty, they read what the powers do
//powers : names from IncarnaPowers. composedPowers : ids of the ones that are ticked in the list of the tree
public record Mutation(int id, String name, Identifier icon, String text, boolean isNegative, List<String> powers, List<Integer> composedPowers)
{
    public static final int MAX_TEXT_LENGTH = 300;

    public static final Codec<Mutation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Mutation::id),
            Codec.STRING.fieldOf("name").forGetter(Mutation::name),
            Identifier.CODEC.fieldOf("icon").forGetter(Mutation::icon),
            Codec.STRING.optionalFieldOf("text", "").forGetter(Mutation::text),
            Codec.BOOL.optionalFieldOf("negative", false).forGetter(Mutation::isNegative),
            Codec.STRING.listOf().fieldOf("powers").forGetter(Mutation::powers),
            Codec.INT.listOf().optionalFieldOf("composed_powers", List.of()).forGetter(Mutation::composedPowers)
    ).apply(instance, Mutation::new));

    public static Mutation create(int id, String name, Identifier icon) {return new Mutation(id, name, icon, "", false, List.of(), List.of());}

    public Mutation withName(String name) {return new Mutation(id, name, icon, text, isNegative, powers, composedPowers);}
    public Mutation withIcon(Identifier icon) {return new Mutation(id, name, icon, text, isNegative, powers, composedPowers);}
    public Mutation withText(String text) {return new Mutation(id, name, icon, text.strip(), isNegative, powers, composedPowers);}
    public Mutation withNegative(boolean isNegative) {return new Mutation(id, name, icon, text, isNegative, powers, composedPowers);}
    public Mutation withPowers(List<String> powers) {return new Mutation(id, name, icon, text, isNegative, powers, composedPowers);}
    public Mutation withComposedPowers(List<Integer> composedPowers) {return new Mutation(id, name, icon, text, isNegative, powers, composedPowers);}

    //true if one of its powers gets stronger with the rank of the group
    public boolean hasRanks() {return powers.stream().anyMatch(IncarnaPowers::hasRanks);}
}
