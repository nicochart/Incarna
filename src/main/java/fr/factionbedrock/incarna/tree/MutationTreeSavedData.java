package fr.factionbedrock.incarna.tree;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

//the tree of the world, saved in data/incarna/mutation_tree.dat
public class MutationTreeSavedData extends SavedData
{
    public static final SavedDataType<MutationTreeSavedData> TYPE = new SavedDataType<>(
            Incarna.id("mutation_tree"),
            () -> new MutationTreeSavedData(MutationTree.EMPTY),
            MutationTree.CODEC.xmap(MutationTreeSavedData::new, MutationTreeSavedData::getTree),
            null
    );

    private MutationTree tree;

    private MutationTreeSavedData(MutationTree tree) {this.tree = tree;}

    public static MutationTreeSavedData get(MinecraftServer server) {return server.getDataStorage().computeIfAbsent(TYPE);}

    public MutationTree getTree() {return tree;}

    public void setTree(MutationTree tree)
    {
        this.tree = tree;
        this.setDirty();
    }
}
