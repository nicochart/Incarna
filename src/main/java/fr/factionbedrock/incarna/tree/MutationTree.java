package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.*;

//Never modified : the "with" methods return a modified copy.
//Nodes, mutations and paths share the same ids, and an id is never used twice : players keep what they own when the tree changes
public record MutationTree(int nextId, List<TreeNode> nodes, List<TreePath> paths, List<PathCut> cuts, LevelSettings levels)
{
    public static final MutationTree EMPTY = new MutationTree(1, List.of(), List.of(), List.of(), LevelSettings.DEFAULT);

    public static final Codec<MutationTree> CODEC = RecordCodecBuilder.<MutationTree>create(instance -> instance.group(
            Codec.INT.fieldOf("next_id").forGetter(MutationTree::nextId),
            TreeNode.CODEC.listOf().fieldOf("nodes").forGetter(MutationTree::nodes),
            TreePath.CODEC.listOf().fieldOf("paths").forGetter(MutationTree::paths),
            PathCut.CODEC.listOf().fieldOf("cuts").forGetter(MutationTree::cuts),
            LevelSettings.CODEC.optionalFieldOf("levels", LevelSettings.DEFAULT).forGetter(MutationTree::levels)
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

    @Nullable public TreeNode getGroupOf(int mutationId)
    {
        for (TreeNode node : nodes)
        {
            if (node.getMutation(mutationId) != null) {return node;}
        }
        return null;
    }

    @Nullable public Mutation getMutation(int id)
    {
        TreeNode group = this.getGroupOf(id);
        return group == null ? null : group.getMutation(id);
    }

    //the node itself, or the group of the mutation
    @Nullable public TreeNode getNodeWith(int id) {return this.getNode(id) != null ? this.getNode(id) : this.getGroupOf(id);}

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

        int highestId = node.mutations().stream().mapToInt(Mutation::id).reduce(node.id(), Math::max);
        return new MutationTree(Math.max(nextId, highestId + 1), List.copyOf(newNodes), paths, cuts, levels);
    }

    public MutationTree withoutNode(int id)
    {
        return new MutationTree(nextId, nodes.stream().filter(node -> node.id() != id).toList(), paths, cuts, levels).cleaned();
    }

    public MutationTree withPath(int from, int to)
    {
        List<TreePath> newPaths = new ArrayList<>(paths);
        newPaths.add(new TreePath(nextId, from, to));
        return new MutationTree(nextId + 1, nodes, List.copyOf(newPaths), cuts, levels);
    }

    public MutationTree withoutPath(int id)
    {
        return new MutationTree(nextId, nodes, paths.stream().filter(path -> path.id() != id).toList(), cuts, levels).cleaned();
    }

    public MutationTree withCut(int pathId, int otherPathId, boolean cut)
    {
        List<PathCut> newCuts = new ArrayList<>(cuts);
        newCuts.removeIf(other -> other.isBetween(pathId, otherPathId));
        if (cut) {newCuts.add(new PathCut(pathId, otherPathId));}
        return new MutationTree(nextId, nodes, paths, List.copyOf(newCuts), levels);
    }

    public MutationTree withLevels(LevelSettings levels) {return new MutationTree(nextId, nodes, paths, cuts, levels);}

    //removes the paths and the cuts of what doesn't exist (anymore)
    private MutationTree cleaned()
    {
        List<TreePath> validPaths = paths.stream().filter(path -> this.canBeLinked(path.from(), path.to())).toList();
        List<Integer> validIds = validPaths.stream().map(TreePath::id).toList();
        return new MutationTree(nextId, nodes, validPaths, cuts.stream().filter(cut -> validIds.contains(cut.path()) && validIds.contains(cut.otherPath())).toList(), levels);
    }
}
