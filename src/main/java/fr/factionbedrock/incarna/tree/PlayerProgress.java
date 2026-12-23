package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.*;

//What a player carries : a starting point (0 if there is none), mutations (id -> rank), and the paths that link them.
//Level = everything that is carried + the points that are not spent yet. Never modified, like MutationTree
public record PlayerProgress(int start, Map<Integer, Integer> mutations, List<Integer> paths, int points, float time, float actions)
{
    //the first point is for the starting point
    public static final PlayerProgress NEW = new PlayerProgress(0, Map.of(), List.of(), 1, 0.0F, 0.0F);

    public static final Codec<PlayerProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("start").forGetter(PlayerProgress::start),
            Codec.unboundedMap(Codec.STRING.xmap(Integer::valueOf, String::valueOf), Codec.INT).fieldOf("mutations").forGetter(PlayerProgress::mutations),
            Codec.INT.listOf().fieldOf("paths").forGetter(PlayerProgress::paths),
            Codec.INT.fieldOf("points").forGetter(PlayerProgress::points),
            Codec.FLOAT.fieldOf("time").forGetter(PlayerProgress::time),
            Codec.FLOAT.fieldOf("actions").forGetter(PlayerProgress::actions)
    ).apply(instance, PlayerProgress::new));

    public int getLevel() {return this.getCarried() + points;}
    public int getCarried() {return (start == 0 ? 0 : 1) + mutations.values().stream().mapToInt(Integer::intValue).sum();}
    public boolean carriesNothing() {return start == 0 && mutations.isEmpty();}
    public int getRank(int mutationId) {return mutations.getOrDefault(mutationId, 0);}
    public boolean owns(TreeNode node) {return node.isStart() ? node.id() == start : node.mutations().stream().anyMatch(mutation -> mutations.containsKey(mutation.id()));}

    //true if only the gauges are different
    public boolean carriesTheSameAs(PlayerProgress other) {return start == other.start && points == other.points && mutations.equals(other.mutations) && paths.equals(other.paths);}

    //Both gauges must be full to gain a level. What is left over counts for the next level, but not further :
    //one night at a monster farm must not fill the actions of ten levels
    public PlayerProgress withExperience(float addedTime, float addedActions, LevelSettings levels)
    {
        int level = this.getLevel(), newPoints = points;
        if (level >= levels.maxLevel()) {return this;}

        float newTime = Math.max(0.0F, time + addedTime), newActions = Math.max(0.0F, actions + addedActions);
        while (level < levels.maxLevel() && Math.min(newTime, newActions) >= levels.getNeed(level))
        {
            newTime -= levels.getNeed(level);
            newActions -= levels.getNeed(level);
            level++;
            newPoints++;
        }
        float limit = level < levels.maxLevel() ? levels.getNeed(level) + levels.getNeed(level + 1) : 0.0F;
        return new PlayerProgress(start, mutations, paths, newPoints, Math.min(newTime, limit), Math.min(newActions, limit));
    }

    public PlayerProgress withPoint() {return new PlayerProgress(start, mutations, paths, points + 1, time, actions);}

    //spends a point : on a starting point, a new mutation, or a new rank
    public PlayerProgress withTaken(TreeNode node, int id)
    {
        if (node.isStart()) {return new PlayerProgress(id, mutations, paths, points - 1, time, actions);}

        Map<Integer, Integer> newMutations = new HashMap<>(mutations);
        newMutations.merge(id, 1, Integer::sum);
        return new PlayerProgress(start, Map.copyOf(newMutations), paths, points - 1, time, actions);
    }

    //keeps only what is in these boxes. The rest is really lost, and the current level starts again
    public PlayerProgress withOnly(MutationTree tree, Set<Integer> nodeIds, Collection<Integer> pathIds)
    {
        Map<Integer, Integer> keptMutations = new HashMap<>(mutations);
        keptMutations.keySet().removeIf(id -> tree.getGroupOf(id) == null || !nodeIds.contains(tree.getGroupOf(id).id()));
        List<Integer> keptPaths = pathIds.stream().filter(id -> nodeIds.contains(tree.getPath(id).from()) && nodeIds.contains(tree.getPath(id).to())).sorted().toList();
        PlayerProgress kept = new PlayerProgress(nodeIds.contains(start) ? start : 0, Map.copyOf(keptMutations), keptPaths, points, time, actions);
        return kept.getCarried() == this.getCarried() ? kept : new PlayerProgress(kept.start, kept.mutations, kept.paths, points, 0.0F, 0.0F);
    }

    //The creator has changed the tree : what doesn't exist anymore, or isn't linked to the rest anymore, is given back as points.
    //So the level stays the same
    public PlayerProgress adaptedTo(MutationTree tree)
    {
        List<TreeNode> ownedNodes = tree.nodes().stream().filter(this::owns).toList();
        Set<Integer> ownedIds = new HashSet<>(ownedNodes.stream().map(TreeNode::id).toList());
        List<Integer> keptPaths = new ArrayList<>(paths);
        keptPaths.removeIf(id -> tree.getPath(id) == null || !ownedIds.contains(tree.getPath(id).from()) || !ownedIds.contains(tree.getPath(id).to()));

        //another path may link what has been separated
        for (TreePath path : tree.paths())
        {
            boolean isBetweenOwned = ownedIds.contains(path.from()) && ownedIds.contains(path.to());
            if (isBetweenOwned && !tree.getPathsCutBy(keptPaths).contains(path.id()) && !tree.getLinkedNodes(path.from(), keptPaths).contains(path.to())) {keptPaths.add(path.id());}
        }

        //the part with the starting point is kept, or the biggest one
        PlayerProgress best = new PlayerProgress(0, Map.of(), List.of(), points, time, actions);
        for (TreeNode node : ownedNodes)
        {
            PlayerProgress part = this.withOnly(tree, tree.getLinkedNodes(node.id(), keptPaths), keptPaths);
            if (part.start != 0 || best.start == 0 && part.getCarried() > best.getCarried()) {best = part;}
        }

        Map<Integer, Integer> keptMutations = new HashMap<>(best.mutations);
        keptMutations.replaceAll((id, rank) -> Math.min(rank, tree.getMutation(id).getMaxRank()));
        PlayerProgress adapted = new PlayerProgress(best.start, Map.copyOf(keptMutations), best.paths, points, time, actions);
        return new PlayerProgress(adapted.start, adapted.mutations, adapted.paths, points + this.getCarried() - adapted.getCarried(), time, actions);
    }
}
