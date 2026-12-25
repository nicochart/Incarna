package fr.factionbedrock.incarna.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaPowerConditions;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

//Finds what a player can reach from each starting point without losing it, and what the creator may have forgotten
public class TreeChecker
{
    private static final int MAX_ROUTES = 2000; //per starting point, in case of a huge tree full of cuts

    private final MutationTree tree;
    private final Map<Integer, Map<Integer, List<Route>>> routes = new HashMap<>(); //starting point id -> group id -> routes between them
    private final Map<Integer, List<TreeNode>> startsLeadingTo = new HashMap<>(); //group id -> starting points
    private final List<Warning> warnings = new ArrayList<>();

    public TreeChecker(MutationTree tree)
    {
        this.tree = tree;
        List<TreeNode> starts = tree.getStarts();
        for (TreeNode start : starts) {this.routes.put(start.id(), this.findRoutes(start));}
        for (TreeNode node : tree.nodes()) {this.startsLeadingTo.put(node.id(), starts.stream().filter(start -> routes.get(start.id()).containsKey(node.id())).toList());}
        this.findMissingThings();
        this.findDetours();
    }

    public MutationTree getTree() {return tree;}
    public List<Warning> getWarnings() {return warnings;}

    //the starting points that a player can keep while taking this group
    public List<TreeNode> getStartsLeadingTo(TreeNode group) {return startsLeadingTo.getOrDefault(group.id(), List.of());}

    //A route can't contain two paths that cut each other : each path it takes closes others.
    //Another route to the same group is only useful if it is shorter, or if it leaves open something that the previous ones close
    private Map<Integer, List<Route>> findRoutes(TreeNode start)
    {
        Map<Integer, List<Route>> foundRoutes = new HashMap<>();
        Queue<Route> queue = new PriorityQueue<>(Comparator.comparingInt(Route::closedPathCount).thenComparingInt(Route::length)); //the best routes first
        queue.add(new Route(null, start, null, new BitSet(), 0));

        for (int i = 0; i < MAX_ROUTES && !queue.isEmpty(); i++)
        {
            Route route = queue.poll();
            for (TreePath path : tree.getPathsOf(route.node().id()))
            {
                TreeNode next = tree.getNode(path.getOtherEnd(route.node().id()));
                if (next.isStart() || route.closedPaths().get(path.id())) {continue;}

                BitSet closedPaths = (BitSet) route.closedPaths().clone();
                for (PathCut cut : tree.cuts())
                {
                    if (cut.concerns(path.id())) {closedPaths.set(cut.path() == path.id() ? cut.otherPath() : cut.path());}
                }
                Route nextRoute = new Route(route, next, path, closedPaths, route.length() + 1);
                List<Route> otherRoutes = foundRoutes.computeIfAbsent(next.id(), id -> new ArrayList<>());
                if (otherRoutes.stream().noneMatch(other -> other.isBetterThan(nextRoute)))
                {
                    otherRoutes.add(nextRoute);
                    queue.add(nextRoute);
                }
            }
        }
        return foundRoutes;
    }

    private void findMissingThings()
    {
        List<TreeNode> starts = tree.getStarts();
        if (starts.isEmpty() && !tree.nodes().isEmpty()) {this.warn(tree.nodes().getFirst().id(), "no_start");}

        Set<Integer> reachable = new HashSet<>();
        Queue<TreeNode> queue = new ArrayDeque<>(starts);
        while (!queue.isEmpty())
        {
            TreeNode node = queue.poll();
            for (TreePath path : tree.getPathsOf(node.id()))
            {
                TreeNode next = tree.getNode(path.getOtherEnd(node.id()));
                if (!next.isStart() && reachable.add(next.id())) {queue.add(next);}
            }
        }

        for (TreeNode node : tree.nodes())
        {
            if (node.isStart() && tree.getPathsOf(node.id()).isEmpty()) {this.warn(node.id(), "start_without_path", node.name());}
            if (!node.isStart() && !starts.isEmpty() && !reachable.contains(node.id())) {this.warn(node.id(), "unreachable_group", node.name());}
            if (!node.isStart() && node.mutations().isEmpty()) {this.warn(node.id(), "empty_group", node.name());}
        }
        for (Mutation mutation : tree.mutations())
        {
            boolean isUseful = !tree.getGroupsWith(mutation.id()).isEmpty();
            if (isUseful && mutation.powers().isEmpty() && mutation.composedPowers().isEmpty()) {this.warn(mutation.id(), "no_power", mutation.name());}
            if (isUseful && tree.getComposedPowers(mutation).stream().anyMatch(this::isUnfinished)) {this.warn(mutation.id(), "incomplete_power", mutation.name());}
        }
    }

    //something must still be chosen, or a mutation of its conditions has been deleted
    private boolean isUnfinished(ComposedPower power)
    {
        return !power.isComplete() || power.lines().stream().flatMap(List::stream).filter(part -> part.type() == IncarnaPowerConditions.MUTATION)
                .flatMap(part -> part.get(IncarnaPowerConditions.MUTATIONS).stream()).anyMatch(id -> tree.getMutation(id) == null);
    }

    //detour : a way to get the first group of another starting point without losing its own
    private void findDetours()
    {
        for (TreeNode start : tree.getStarts())
        {
            for (TreeNode otherStart : tree.getStarts())
            {
                Route shortest = null;
                for (TreePath path : tree.getPathsOf(otherStart.id()))
                {
                    int groupId = path.getOtherEnd(otherStart.id());
                    if (tree.areLinked(start.id(), groupId)) {continue;}
                    for (Route route : routes.get(start.id()).getOrDefault(groupId, List.of()))
                    {
                        if (shortest == null || route.length() < shortest.length()) {shortest = route;}
                    }
                }

                if (shortest != null)
                {
                    List<TreeNode> nodes = shortest.getNodes();
                    String through = nodes.subList(1, nodes.size() - 1).stream().map(TreeNode::name).collect(Collectors.joining(", "));
                    this.warn(shortest.path().id(), "detour", start.name(), nodes.getLast().name(), through);
                }
            }
        }
    }

    private void warn(int targetId, String warning, Object ... args)
    {
        this.warnings.add(new Warning(targetId, Component.translatable("gui." + Incarna.MOD_ID + ".mutation_tree.warning." + warning, args)));
    }

    //targetId : the node, the mutation or the path to look at
    public record Warning(int targetId, Component text) {}

    private record Route(@Nullable Route previous, TreeNode node, @Nullable TreePath path, BitSet closedPaths, int length)
    {
        public int closedPathCount() {return closedPaths.cardinality();}

        public boolean isBetterThan(Route other)
        {
            BitSet closedOnlyByThis = (BitSet) closedPaths.clone();
            closedOnlyByThis.andNot(other.closedPaths());
            return length <= other.length() && closedOnlyByThis.isEmpty();
        }

        public List<TreeNode> getNodes()
        {
            List<TreeNode> nodes = previous == null ? new ArrayList<>() : previous.getNodes();
            nodes.add(node);
            return nodes;
        }
    }
}
