package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import fr.factionbedrock.incarna.client.gui.PanelScreen;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.tree.*;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

//The mutation tree of the world.
//MutationTreeScreen is the editor, PlayerTreeScreen is for the players
public abstract class TreeScreen extends PanelScreen
{
    protected static boolean wasEditing = false;

    protected final TreeCanvas canvas;
    protected int selectedId = 0;
    protected double dragDistance;
    private double scrolledSteps;

    protected TreeScreen(TreeCanvas canvas)
    {
        super(text("title"));
        this.canvas = canvas;
    }

    //a creator finds the screen they have used last. A tree without starting point has to be edited first
    public static TreeScreen create(Player player)
    {
        boolean canEdit = PlayerHelper.canEditMutationTree(player);
        return canEdit && (wasEditing || ServerLoadedTree.TREE.getStarts().isEmpty()) ? new MutationTreeScreen() : new PlayerTreeScreen();
    }

    public abstract MutationTree getTree();
    protected abstract SidePanel<?> getPanel();
    public int getSelectedId() {return selectedId;}
    public MutableComponent getPathName(TreePath path) {return Component.literal(this.getTree().getNode(path.from()).name() + " – " + this.getTree().getNode(path.to()).name());}

    // ----- selection -----

    public void select(int id)
    {
        this.selectedId = id;
        this.requestRefresh();
    }

    //selects something, and moves the view if it is outside
    public void show(int id)
    {
        TreePath path = this.getTree().getPath(id);
        TreeNode node = path == null ? this.getTree().getNodeWith(id) : this.getTree().getNode(path.from()), otherNode = path == null ? node : this.getTree().getNode(path.to());
        if (node != null && !(canvas.isVisible(node) && canvas.isVisible(otherNode))) {canvas.centerOn((node.x() + otherNode.x()) / 2.0D, (node.y() + otherNode.y()) / 2.0D);}
        this.select(id);
    }

    // ----- mouse and keyboard -----

    //the mouse can move a little during a simple click
    protected boolean hasMoved() {return dragDistance > 4.0D;}

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (!canvas.contains(mouseX, mouseY)) {return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);}
        this.scrolledSteps += scrollY;
        canvas.zoom((int) scrolledSteps, mouseX, mouseY);
        this.scrolledSteps -= (int) scrolledSteps;
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (super.keyPressed(event)) {return true;}
        if (this.getFocused() instanceof EditBox || !IncarnaKeyBinds.TREE_KEY.matches(event)) {return false;}
        this.onClose();
        return true;
    }

    // ----- drawing -----

    protected abstract boolean isMouseBusy(); //something is being dragged
    protected abstract void drawTree(GuiGraphicsExtractor graphics, TreeCanvas.Target target, int mouseX, int mouseY);
    protected abstract Component getHint(TreeCanvas.Target target, int mouseX, int mouseY);

    protected List<Component> getTooltip(TreeCanvas.Target target)
    {
        List<Component> lines = new ArrayList<>();
        if (target.type() == TreeCanvas.TargetType.MUTATION)
        {
            Mutation mutation = this.getTree().getMutation(target.id());
            lines.add(Component.literal(mutation.name()));
            for (String power : mutation.powers()) {lines.add(SidePanel.getPowerName(power).append(" – ").append(SidePanel.getPowerDescription(power)).withStyle(ChatFormatting.GRAY));}
            for (ComposedPower power : this.getTree().getWorkingPowers(mutation)) {lines.add(new PowerTexts(this.getTree(), 2).getNameAndDescription(power).withStyle(ChatFormatting.GRAY));}
        }
        if (target.type() == TreeCanvas.TargetType.PATH && this.getTree().hasCuts(target.id()))
        {
            lines.add(text("path.cuts"));
            for (TreePath path : this.getTree().paths())
            {
                if (this.getTree().areCut(path.id(), target.id())) {lines.add(Component.empty().append(TreeCanvas.SCISSORS).append(" ").append(this.getPathName(path)).withColor(TreeCanvas.CUT_COLOR));}
            }
        }
        return lines;
    }

    //what is under the mouse, on the tree or in the list of the panel
    protected TreeCanvas.Target getTarget(int mouseX, int mouseY)
    {
        int rowTargetId = this.getPanel().getHoveredTargetId();
        return rowTargetId != 0 ? new TreeCanvas.Target(TreeCanvas.TargetType.NODE, rowTargetId) : canvas.getTarget(mouseX, mouseY);
    }

    @Override protected void drawContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        TreeCanvas.Target target = this.getTarget(mouseX, mouseY);
        canvas.startDrawing(graphics);
        this.drawTree(graphics, target, mouseX, mouseY);
        canvas.endDrawing(graphics);
        this.drawHint(graphics, this.getHint(target, mouseX, mouseY));

        if (!canvas.contains(mouseX, mouseY) || this.isMouseBusy()) {return;}
        if (target.type() != TreeCanvas.TargetType.NOTHING) {graphics.requestCursor(CursorTypes.POINTING_HAND);}
        List<FormattedCharSequence> lines = this.getTooltip(target).stream().flatMap(line -> this.font.split(line, 200).stream()).toList();
        if (!lines.isEmpty()) {graphics.setTooltipForNextFrame(lines, mouseX, mouseY);}
    }

    //in the middle if there is no tree, at the bottom if there is one
    private void drawHint(GuiGraphicsExtractor graphics, Component hint)
    {
        boolean isEmpty = this.getTree().nodes().isEmpty();
        int treeWidth = this.width - PANEL_WIDTH;
        List<FormattedCharSequence> lines = this.font.split(hint, isEmpty ? Math.min(180, treeWidth - 8) : treeWidth - 8);
        int y = isEmpty ? this.height / 2 - 10 : this.height - 10 * lines.size();
        if (!isEmpty) {graphics.fill(0, y - 3, lines.stream().mapToInt(this.font::width).max().orElse(0) + 8, this.height, BAR_COLOR);}
        for (FormattedCharSequence line : lines)
        {
            graphics.text(this.font, line, isEmpty ? (treeWidth - this.font.width(line)) / 2 : 4, y, HINT_COLOR, false);
            y += 10;
        }
    }
}
