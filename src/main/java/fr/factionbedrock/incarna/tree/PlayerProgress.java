package fr.factionbedrock.incarna.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.*;

//What a player carries : a starting point (0 if there is none), groups of mutations (id -> rank), and the paths that link them.
//Level = everything that is carried + the points that are not spent yet. Never modified, like MutationTree
public record PlayerProgress(int start, Map<Integer, Integer> groups, List<Integer> paths, int points, float time, float actions)
{
    //the first point is for the starting point
    public static final PlayerProgress NEW = new PlayerProgress(0, Map.of(), List.of(), 1, 0.0F, 0.0F);

    public static final Codec<PlayerProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("start").forGetter(PlayerProgress::start),
            Codec.unboundedMap(Codec.STRING.xmap(Integer::valueOf, String::valueOf), Codec.INT).fieldOf("groups").forGetter(PlayerProgress::groups),
            Codec.INT.listOf().fieldOf("paths").forGetter(PlayerProgress::paths),
            Codec.INT.fieldOf("points").forGetter(PlayerProgress::points),
            Codec.FLOAT.fieldOf("time").forGetter(PlayerProgress::time),
            Codec.FLOAT.fieldOf("actions").forGetter(PlayerProgress::actions)
    ).apply(instance, PlayerProgress::new));

    public int getLevel() {return this.getCarried() + points;}
    public int getCarried() {return (start == 0 ? 0 : 1) + groups.values().stream().mapToInt(Integer::intValue).sum();}
    public boolean carriesNothing() {return start == 0 && groups.isEmpty();}
    public int getRank(int groupId) {return groups.getOrDefault(groupId, 0);}
    public boolean owns(TreeNode node) {return node.isStart() ? node.id() == start : groups.containsKey(node.id());}

    //id -> rank. A mutation that comes from several groups only counts once, with the highest rank
    public Map<Integer, Integer> getMutations(MutationTree tree)
    {
        Map<Integer, Integer> mutations = new HashMap<>();
        for (TreeNode node : tree.nodes())
        {
            if (this.getRank(node.id()) > 0) {node.mutations().forEach(id -> mutations.merge(id, this.getRank(node.id()), Math::max));}
        }
        return mutations;
    }

    //true if only the gauges are different
    public boolean carriesTheSameAs(PlayerProgress other) {return start == other.start && points == other.points && groups.equals(other.groups) && paths.equals(other.paths);}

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
        return new PlayerProgress(start, groups, paths, newPoints, Math.min(newTime, limit), Math.min(newActions, limit));
    }

    public PlayerProgress withPoint() {return new PlayerProgress(start, groups, paths, points + 1, time, actions);}

    //spends a point : on a starting point, a new group, or a new rank
    public PlayerProgress withTaken(TreeNode node)
    {
        if (node.isStart()) {return new PlayerProgress(node.id(), groups, paths, points - 1, time, actions);}

        Map<Integer, Integer> newGroups = new HashMap<>(groups);
        newGroups.merge(node.id(), 1, Integer::sum);
        return new PlayerProgress(start, Map.copyOf(newGroups), paths, points - 1, time, actions);
    }

    //keeps only what is in these boxes. The rest is really lost, and the current level starts again
    public PlayerProgress withOnly(MutationTree tree, Set<Integer> nodeIds, Collection<Integer> pathIds)
    {
        Map<Integer, Integer> keptGroups = new HashMap<>(groups);
        keptGroups.keySet().retainAll(nodeIds);
        List<Integer> keptPaths = pathIds.stream().filter(id -> nodeIds.contains(tree.getPath(id).from()) && nodeIds.contains(tree.getPath(id).to())).sorted().toList();
        PlayerProgress kept = new PlayerProgress(nodeIds.contains(start) ? start : 0, Map.copyOf(keptGroups), keptPaths, points, time, actions);
        return kept.getCarried() == this.getCarried() ? kept : new PlayerProgress(kept.start, kept.groups, kept.paths, points, 0.0F, 0.0F);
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

        Map<Integer, Integer> keptGroups = new HashMap<>(best.groups);
        keptGroups.replaceAll((id, rank) -> Math.min(rank, tree.getMaxRank(tree.getNode(id))));
        PlayerProgress adapted = new PlayerProgress(best.start, Map.copyOf(keptGroups), best.paths, points, time, actions);
        return new PlayerProgress(adapted.start, adapted.groups, adapted.paths, points + this.getCarried() - adapted.getCarried(), time, actions);
    }
}
