package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

//taking one of these two paths cuts the other one
public record PathCut(int path, int otherPath)
{
    public static final Codec<PathCut> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("path").forGetter(PathCut::path),
            Codec.INT.fieldOf("other_path").forGetter(PathCut::otherPath)
    ).apply(instance, PathCut::new));

    public boolean concerns(int pathId) {return path == pathId || otherPath == pathId;}
    public boolean isBetween(int pathId, int otherPathId) {return pathId != otherPathId && this.concerns(pathId) && this.concerns(otherPathId);}
}
