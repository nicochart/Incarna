package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

//Never modified : the "with" methods return a modified copy.
//Nodes, mutations, paths and composed powers share the same ids, and an id is never used twice : players keep what they own when the tree changes.
//mutations and composedPowers : they do nothing until they are ticked, in a group for a mutation, in a mutation for a power
public record MutationTree(int nextId, List<TreeNode> nodes, List<TreePath> paths, List<PathCut> cuts, LevelSettings levels, List<Mutation> mutations, List<ComposedPower> composedPowers)
{
    public static final MutationTree EMPTY = new MutationTree(1, List.of(), List.of(), List.of(), LevelSettings.DEFAULT, List.of(), List.of());

    public static final Codec<MutationTree> CODEC = RecordCodecBuilder.<MutationTree>create(instance -> instance.group(
            Codec.INT.fieldOf("next_id").forGetter(MutationTree::nextId),
            TreeNode.CODEC.listOf().fieldOf("nodes").forGetter(MutationTree::nodes),
            TreePath.CODEC.listOf().fieldOf("paths").forGetter(MutationTree::paths),
            PathCut.CODEC.listOf().fieldOf("cuts").forGetter(MutationTree::cuts),
            LevelSettings.CODEC.optionalFieldOf("levels", LevelSettings.DEFAULT).forGetter(MutationTree::levels),
            Mutation.CODEC.listOf().optionalFieldOf("mutations", List.of()).forGetter(MutationTree::mutations),
            ComposedPower.LIST_CODEC.optionalFieldOf("composed_powers", List.of()).forGetter(MutationTree::composedPowers)
    ).apply(instance, MutationTree::new)).xmap(MutationTree::cleaned, tree -> tree);

    @Nullable public TreeNode getNode(int id)
    {
        for (TreeNode node : nodes)
        {
            if (node.id() == id) {return node;}
        }
        return null;
    }

    @Nullable public TreePath getPath(int id)
    {
        for (TreePath path : paths)
        {
            if (path.id() == id) {return path;}
        }
        return null;
    }

    @Nullable public Mutation getMutation(int id)
    {
        for (Mutation mutation : mutations)
        {
            if (mutation.id() == id) {return mutation;}
        }
        return null;
    }

    @Nullable public ComposedPower getComposedPower(int id)
    {
        for (ComposedPower power : composedPowers)
        {
            if (power.id() == id) {return power;}
        }
        return null;
    }

    //the positive ones first
    public List<Mutation> getMutations(TreeNode group) {return group.mutations().stream().map(this::getMutation).sorted(Comparator.comparing(Mutation::isNegative)).toList();}
    public List<TreeNode> getGroupsWith(int mutationId) {return nodes.stream().filter(node -> node.mutations().contains(mutationId)).toList();}

    //ranks are useless if none of the powers gets stronger
    public boolean canHaveRanks(TreeNode group) {return group.mutations().stream().anyMatch(id -> this.getMutation(id).hasRanks());}
    public int getMaxRank(TreeNode group) {return this.canHaveRanks(group) ? group.ranks() : 1;}

    public List<ComposedPower> getComposedPowers(Mutation mutation) {return composedPowers.stream().filter(power -> mutation.composedPowers().contains(power.id())).toList();}
    public List<ComposedPower> getWorkingPowers(Mutation mutation) {return this.getComposedPowers(mutation).stream().filter(ComposedPower::isComplete).toList();}
    public List<Mutation> getMutationsWith(ComposedPower power) {return mutations.stream().filter(mutation -> mutation.composedPowers().contains(power.id())).toList();}

    public List<TreeNode> getStarts() {return nodes.stream().filter(TreeNode::isStart).toList();}
    public List<TreePath> getPathsOf(int nodeId) {return paths.stream().filter(path -> path.links(nodeId)).toList();}

    public boolean areCut(int pathId, int otherPathId) {return cuts.stream().anyMatch(cut -> cut.isBetween(pathId, otherPathId));}
    public boolean hasCuts(int pathId) {return cuts.stream().anyMatch(cut -> cut.concerns(pathId));}

    public Set<Integer> getPathsCutBy(Collection<Integer> pathIds)
    {
        Set<Integer> cutPaths = new HashSet<>();
        for (PathCut cut : cuts)
        {
            if (pathIds.contains(cut.path())) {cutPaths.add(cut.otherPath());}
            if (pathIds.contains(cut.otherPath())) {cutPaths.add(cut.path());}
        }
        return cutPaths;
    }

    //every node that can be reached from this one with these paths only
    public Set<Integer> getLinkedNodes(int nodeId, Collection<Integer> pathIds)
    {
        Set<Integer> linkedNodes = new HashSet<>(Set.of(nodeId));
        Queue<Integer> queue = new ArrayDeque<>(linkedNodes);
        while (!queue.isEmpty())
        {
            int id = queue.poll();
            for (TreePath path : paths)
            {
                if (path.links(id) && pathIds.contains(path.id()) && linkedNodes.add(path.getOtherEnd(id))) {queue.add(path.getOtherEnd(id));}
            }
        }
        return linkedNodes;
    }

    public boolean areLinked(int nodeId, int otherNodeId) {return paths.stream().anyMatch(path -> path.links(nodeId) && path.getOtherEnd(nodeId) == otherNodeId);}

    //two starting points can't be linked
    public boolean canBeLinked(int nodeId, int otherNodeId)
    {
        TreeNode node = this.getNode(nodeId), otherNode = this.getNode(otherNodeId);
        return node != null && otherNode != null && nodeId != otherNodeId && !(node.isStart() && otherNode.isStart());
    }

    //adds the node, or replaces the one with the same id
    public MutationTree withNode(TreeNode node)
    {
        List<TreeNode> newNodes = new ArrayList<>(nodes);
        TreeNode previousNode = this.getNode(node.id());
        if (previousNode == null) {newNodes.add(node);}
        else {newNodes.set(newNodes.indexOf(previousNode), node);}
        return new MutationTree(Math.max(nextId, node.id() + 1), List.copyOf(newNodes), paths, cuts, levels, mutations, composedPowers);
    }

    public MutationTree withoutNode(int id)
    {
        return new MutationTree(nextId, nodes.stream().filter(node -> node.id() != id).toList(), paths, cuts, levels, mutations, composedPowers).cleaned();
    }

    public MutationTree withPath(int from, int to)
    {
        List<TreePath> newPaths = new ArrayList<>(paths);
        newPaths.add(new TreePath(nextId, from, to));
        return new MutationTree(nextId + 1, nodes, List.copyOf(newPaths), cuts, levels, mutations, composedPowers);
    }

    public MutationTree withoutPath(int id)
    {
        return new MutationTree(nextId, nodes, paths.stream().filter(path -> path.id() != id).toList(), cuts, levels, mutations, composedPowers).cleaned();
    }

    public MutationTree withCut(int pathId, int otherPathId, boolean cut)
    {
        List<PathCut> newCuts = new ArrayList<>(cuts);
        newCuts.removeIf(other -> other.isBetween(pathId, otherPathId));
        if (cut) {newCuts.add(new PathCut(pathId, otherPathId));}
        return new MutationTree(nextId, nodes, paths, List.copyOf(newCuts), levels, mutations, composedPowers);
    }

    public MutationTree withLevels(LevelSettings levels) {return new MutationTree(nextId, nodes, paths, cuts, levels, mutations, composedPowers);}

    //adds the mutation, or replaces the one with the same id
    public MutationTree withMutation(Mutation mutation)
    {
        List<Mutation> newMutations = new ArrayList<>(mutations);
        Mutation previousMutation = this.getMutation(mutation.id());
        if (previousMutation == null) {newMutations.add(mutation);}
        else {newMutations.set(newMutations.indexOf(previousMutation), mutation);}
        return new MutationTree(Math.max(nextId, mutation.id() + 1), nodes, paths, cuts, levels, List.copyOf(newMutations), composedPowers);
    }

    public MutationTree withoutMutation(int id)
    {
        return new MutationTree(nextId, nodes, paths, cuts, levels, mutations.stream().filter(mutation -> mutation.id() != id).toList(), composedPowers).cleaned();
    }

    //adds the power, or replaces the one with the same id
    public MutationTree withComposedPower(ComposedPower power)
    {
        List<ComposedPower> newPowers = new ArrayList<>(composedPowers);
        ComposedPower previousPower = this.getComposedPower(power.id());
        if (previousPower == null) {newPowers.add(power);}
        else {newPowers.set(newPowers.indexOf(previousPower), power);}
        return new MutationTree(Math.max(nextId, power.id() + 1), nodes, paths, cuts, levels, mutations, List.copyOf(newPowers));
    }

    public MutationTree withoutComposedPower(int id)
    {
        return new MutationTree(nextId, nodes, paths, cuts, levels, mutations, composedPowers.stream().filter(power -> power.id() != id).toList()).cleaned();
    }

    //removes the paths and the cuts of what doesn't exist (anymore), and unticks the mutations and the powers that don't
    private MutationTree cleaned()
    {
        List<TreePath> validPaths = paths.stream().filter(path -> this.canBeLinked(path.from(), path.to())).toList();
        List<Integer> validIds = validPaths.stream().map(TreePath::id).toList();
        List<PathCut> validCuts = cuts.stream().filter(cut -> validIds.contains(cut.path()) && validIds.contains(cut.otherPath())).toList();
        Set<Integer> mutationIds = mutations.stream().map(Mutation::id).collect(Collectors.toSet()), powerIds = composedPowers.stream().map(ComposedPower::id).collect(Collectors.toSet());
        List<TreeNode> validNodes = nodes.stream().map(node -> node.withMutations(keepExisting(node.mutations(), mutationIds))).toList();
        List<Mutation> validMutations = mutations.stream().map(mutation -> mutation.withComposedPowers(keepExisting(mutation.composedPowers(), powerIds))).toList();
        return new MutationTree(nextId, validNodes, validPaths, validCuts, levels, validMutations, composedPowers);
    }

    private static List<Integer> keepExisting(List<Integer> ids, Set<Integer> existingIds) {return ids.stream().filter(existingIds::contains).distinct().toList();}
}
