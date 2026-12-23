package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

//links two nodes. A path between two groups can be taken in both directions
public record TreePath(int id, int from, int to)
{
    public static final Codec<TreePath> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(TreePath::id),
            Codec.INT.fieldOf("from").forGetter(TreePath::from),
            Codec.INT.fieldOf("to").forGetter(TreePath::to)
    ).apply(instance, TreePath::new));

    public boolean links(int nodeId) {return from == nodeId || to == nodeId;}
    public int getOtherEnd(int nodeId) {return from == nodeId ? to : from;}
}
