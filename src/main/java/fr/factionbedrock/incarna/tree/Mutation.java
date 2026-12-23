package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;

//powers : names from IncarnaPowers. Can be empty, or contain several powers (a bonus and its malus for example)
public record Mutation(int id, String name, Identifier icon, List<String> powers)
{
    public static final Codec<Mutation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Mutation::id),
            Codec.STRING.fieldOf("name").forGetter(Mutation::name),
            Identifier.CODEC.fieldOf("icon").forGetter(Mutation::icon),
            Codec.STRING.listOf().fieldOf("powers").forGetter(Mutation::powers)
    ).apply(instance, Mutation::new));

    public Mutation withName(String name) {return new Mutation(id, name, icon, powers);}
    public Mutation withIcon(Identifier icon) {return new Mutation(id, name, icon, powers);}
    public Mutation withPowers(List<String> powers) {return new Mutation(id, name, icon, powers);}
}
