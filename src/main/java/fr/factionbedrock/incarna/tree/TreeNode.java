package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

//A box of the tree : a starting point, or a group of mutations. color is only used by starting points, singleChoice and mutations only by groups
public record TreeNode(int id, boolean isStart, String name, Identifier icon, int x, int y, DyeColor color, boolean singleChoice, List<Mutation> mutations)
{
    public static final Codec<TreeNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(TreeNode::id),
            Codec.BOOL.fieldOf("start").forGetter(TreeNode::isStart),
            Codec.STRING.fieldOf("name").forGetter(TreeNode::name),
            Identifier.CODEC.fieldOf("icon").forGetter(TreeNode::icon),
            Codec.INT.fieldOf("x").forGetter(TreeNode::x),
            Codec.INT.fieldOf("y").forGetter(TreeNode::y),
            DyeColor.CODEC.optionalFieldOf("color", DyeColor.WHITE).forGetter(TreeNode::color),
            Codec.BOOL.optionalFieldOf("single_choice", false).forGetter(TreeNode::singleChoice),
            Mutation.CODEC.listOf().optionalFieldOf("mutations", List.of()).forGetter(TreeNode::mutations)
    ).apply(instance, TreeNode::new));

    public static TreeNode start(int id, String name, Identifier icon, int x, int y, DyeColor color) {return new TreeNode(id, true, name, icon, x, y, color, false, List.of());}
    public static TreeNode group(int id, String name, Identifier icon, int x, int y) {return new TreeNode(id, false, name, icon, x, y, DyeColor.WHITE, false, List.of());}

    public TreeNode withName(String name) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, mutations);}
    public TreeNode withIcon(Identifier icon) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, mutations);}
    public TreeNode withPos(int x, int y) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, mutations);}
    public TreeNode withColor(DyeColor color) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, mutations);}
    public TreeNode withSingleChoice(boolean singleChoice) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, mutations);}
    public TreeNode withMutations(List<Mutation> mutations) {return new TreeNode(id, isStart, name, icon, x, y, color, singleChoice, List.copyOf(mutations));}

    @Nullable public Mutation getMutation(int mutationId)
    {
        for (Mutation mutation : mutations)
        {
            if (mutation.id() == mutationId) {return mutation;}
        }
        return null;
    }

    public TreeNode withMutation(Mutation mutation, int index)
    {
        List<Mutation> newMutations = new ArrayList<>(this.mutations);
        newMutations.removeIf(other -> other.id() == mutation.id());
        newMutations.add(Math.clamp(index, 0, newMutations.size()), mutation);
        return this.withMutations(newMutations);
    }

    public TreeNode withoutMutation(int mutationId)
    {
        return this.withMutations(mutations.stream().filter(mutation -> mutation.id() != mutationId).toList());
    }

    //powerIds : the composed powers that still exist
    public TreeNode withoutMissingPowers(Set<Integer> powerIds)
    {
        return this.withMutations(mutations.stream().map(mutation -> mutation.withComposedPowers(mutation.composedPowers().stream().filter(powerIds::contains).toList())).toList());
    }
}
