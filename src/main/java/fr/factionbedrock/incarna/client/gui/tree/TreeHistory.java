package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.tree.MutationTree;

import java.util.ArrayDeque;
import java.util.Deque;

//The tree being edited, with its previous versions
public class TreeHistory
{
    private static final int MAX_SIZE = 200;

    private final Deque<MutationTree> previousTrees = new ArrayDeque<>();
    private final Deque<MutationTree> nextTrees = new ArrayDeque<>();
    private MutationTree tree;
    private String lastAction = "";

    public TreeHistory(MutationTree tree) {this.tree = tree;}

    public MutationTree getTree() {return tree;}
    public boolean canUndo() {return !previousTrees.isEmpty();}
    public boolean canRedo() {return !nextTrees.isEmpty();}

    //the same action several times in a row is undone at once (typing a name, dragging a box). An empty action is always undone alone
    public void change(MutationTree newTree, String action)
    {
        if (newTree.equals(tree)) {return;}
        if (action.isEmpty() || !action.equals(lastAction))
        {
            previousTrees.push(tree);
            if (previousTrees.size() > MAX_SIZE) {previousTrees.removeLast();}
        }
        this.nextTrees.clear();
        this.tree = newTree;
        this.lastAction = action;
    }

    public void endAction() {this.lastAction = "";}

    public void undo()
    {
        if (!this.canUndo()) {return;}
        nextTrees.push(tree);
        this.tree = previousTrees.pop();
        this.endAction();
    }

    public void redo()
    {
        if (!this.canRedo()) {return;}
        previousTrees.push(tree);
        this.tree = nextTrees.pop();
        this.endAction();
    }

    public void reset(MutationTree tree)
    {
        previousTrees.clear();
        nextTrees.clear();
        this.tree = tree;
        this.endAction();
    }
}
