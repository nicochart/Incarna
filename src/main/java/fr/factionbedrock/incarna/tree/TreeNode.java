package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.List;

//A box of the tree : a starting point, or a group of mutations. color is only used by starting points, ranks and mutations only by groups.
//mutations : ids of the ones that are ticked in the list of the tree. A player gets all of them at once
public record TreeNode(int id, boolean isStart, String name, Identifier icon, int x, int y, DyeColor color, int ranks, List<Integer> mutations)
{
    public static final int MAX_RANKS = 3;

    public static final Codec<TreeNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(TreeNode::id),
            Codec.BOOL.fieldOf("start").forGetter(TreeNode::isStart),
            Codec.STRING.fieldOf("name").forGetter(TreeNode::name),
            Identifier.CODEC.fieldOf("icon").forGetter(TreeNode::icon),
            Codec.INT.fieldOf("x").forGetter(TreeNode::x),
            Codec.INT.fieldOf("y").forGetter(TreeNode::y),
            DyeColor.CODEC.optionalFieldOf("color", DyeColor.WHITE).forGetter(TreeNode::color),
            Codec.intRange(1, MAX_RANKS).optionalFieldOf("ranks", 1).forGetter(TreeNode::ranks),
            Codec.INT.listOf().lenientOptionalFieldOf("mutations", List.of()).forGetter(TreeNode::mutations)
    ).apply(instance, TreeNode::new));

    public static TreeNode start(int id, String name, Identifier icon, int x, int y, DyeColor color) {return new TreeNode(id, true, name, icon, x, y, color, 1, List.of());}
    public static TreeNode group(int id, String name, Identifier icon, int x, int y) {return new TreeNode(id, false, name, icon, x, y, DyeColor.WHITE, 1, List.of());}

    public TreeNode withName(String name) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, mutations);}
    public TreeNode withIcon(Identifier icon) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, mutations);}
    public TreeNode withPos(int x, int y) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, mutations);}
    public TreeNode withColor(DyeColor color) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, mutations);}
    public TreeNode withRanks(int ranks) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, mutations);}
    public TreeNode withMutations(List<Integer> mutations) {return new TreeNode(id, isStart, name, icon, x, y, color, ranks, List.copyOf(mutations));}

    public TreeNode withMutation(int mutationId, int index)
    {
        List<Integer> newMutations = new ArrayList<>(this.mutations);
        newMutations.removeIf(id -> id == mutationId);
        newMutations.add(Math.clamp(index, 0, newMutations.size()), mutationId);
        return this.withMutations(newMutations);
    }

    public TreeNode withoutMutation(int mutationId) {return this.withMutations(mutations.stream().filter(id -> id != mutationId).toList());}
}
