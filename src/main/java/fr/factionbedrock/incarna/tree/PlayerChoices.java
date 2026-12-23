package fr.factionbedrock.incarna.tree;

import org.jetbrains.annotations.Nullable;

import java.util.*;

//What a player can take in the tree, and what it would cost
public class PlayerChoices
{
    private final MutationTree tree;
    private final PlayerProgress progress;
    private final Map<Integer, List<Crossing>> crossings = new HashMap<>(); //node id -> ways to enter it

    public PlayerChoices(MutationTree tree, PlayerProgress progress)
    {
        this.tree = tree;
        this.progress = progress;
    }

    public MutationTree getTree() {return tree;}
    public PlayerProgress getProgress() {return progress;}

    //every way to enter a box, the cheapest first. Empty if it can't be entered
    public List<Crossing> getCrossings(TreeNode node) {return crossings.computeIfAbsent(node.id(), id -> this.findCrossings(node));}

    private List<Crossing> findCrossings(TreeNode node)
    {
        if (progress.owns(node) || progress.carriesNothing() && node.isStart()) {return List.of(new Crossing(null, List.of(), List.of(), progress));}
        if (progress.start() != 0 && node.isStart()) {return List.of();} //a second starting point can't be taken before losing the first one

        List<TreePath> pathsToNode = tree.getPathsOf(node.id()).stream().filter(path -> progress.owns(tree.getNode(path.getOtherEnd(node.id())))).toList();
        List<Crossing> foundCrossings = new ArrayList<>();
        for (TreePath path : pathsToNode)
        {
            Crossing crossing = this.cross(node, path, pathsToNode);
            if (foundCrossings.stream().noneMatch(other -> other.progress().equals(crossing.progress()))) {foundCrossings.add(crossing);}
        }
        foundCrossings.sort(Comparator.comparingInt(this::getLostLevels).thenComparingInt(crossing -> crossing.cutPaths().size()));
        return foundCrossings;
    }

    private Crossing cross(TreeNode node, TreePath path, List<TreePath> pathsToNode)
    {
        List<Integer> takenPaths = new ArrayList<>(progress.paths());
        takenPaths.removeAll(tree.getPathsCutBy(List.of(path.id())));
        takenPaths.add(path.id());
        //the other paths that lead here are taken too, as long as nothing cuts them
        for (TreePath other : pathsToNode)
        {
            if (!takenPaths.contains(other.id()) && !tree.getPathsCutBy(takenPaths).contains(other.id())) {takenPaths.add(other.id());}
        }

        //only what is still linked to this box is kept
        Set<Integer> keptNodes = tree.getLinkedNodes(node.id(), takenPaths);
        PlayerProgress newProgress = progress.withOnly(tree, keptNodes, takenPaths);
        List<TreeNode> lostNodes = tree.nodes().stream().filter(other -> progress.owns(other) && !keptNodes.contains(other.id())).toList();

        Set<Integer> cutBefore = tree.getPathsCutBy(progress.paths()), cutAfter = tree.getPathsCutBy(newProgress.paths());
        List<TreePath> cutPaths = tree.paths().stream().filter(other -> cutAfter.contains(other.id()) && !cutBefore.contains(other.id())).toList();
        return new Crossing(path, cutPaths, lostNodes, newProgress);
    }

    public int getLostLevels(Crossing crossing) {return progress.getLevel() - crossing.progress().getLevel();}

    //Why this starting point or this mutation can't be taken, null if it can. Also used as a translation key
    @Nullable public String getObstacle(int id)
    {
        TreeNode node = tree.getNodeWith(id);
        if (node == null || node.id() == id && !node.isStart()) {return "no_path";}

        if (node.isStart())
        {
            if (progress.start() == id) {return "owned_start";}
            if (progress.start() != 0) {return "other_start";}
        }
        else
        {
            int rank = progress.getRank(id);
            if (rank > 0 && rank >= node.getMutation(id).getMaxRank()) {return rank == 1 ? "owned" : "max_rank";}
            if (rank == 0 && node.singleChoice() && progress.owns(node)) {return "other_choice";}
        }

        if (this.getCrossings(node).isEmpty()) {return progress.carriesNothing() ? "no_start" : "no_path";}
        return progress.points() < 1 ? "no_point" : null;
    }

    //the progress of the player after taking this, null if it is impossible. pathId : 0 if there is no path to take
    @Nullable public PlayerProgress take(int id, int pathId)
    {
        if (this.getObstacle(id) != null) {return null;}

        TreeNode node = tree.getNodeWith(id);
        for (Crossing crossing : this.getCrossings(node))
        {
            if (crossing.getPathId() == pathId) {return crossing.progress().withTaken(node, id);}
        }
        return null;
    }

    //path : null if there is nothing to cross. cutPaths : closed by this crossing, even if the player was not using them.
    //progress : without what is taken on the other side
    public record Crossing(@Nullable TreePath path, List<TreePath> cutPaths, List<TreeNode> lostNodes, PlayerProgress progress)
    {
        public int getPathId() {return path == null ? 0 : path.id();}
    }
}
