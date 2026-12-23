package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.tree.*;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

//The mutation tree of the world, with a toolbar at the top and a panel on the right.
//MutationTreeScreen is the editor, PlayerTreeScreen is for the players
public abstract class TreeScreen extends Screen
{
    protected static final int TOOLBAR_HEIGHT = 24;
    protected static final int PANEL_WIDTH = 140;
    protected static final int ICON_BUTTON_WIDTH = 18;
    private static final int BAR_COLOR = 0xFF20232A;
    private static final int BAR_BORDER_COLOR = 0xFF3B414D;
    private static final int HINT_COLOR = 0xFFB4BCCB;

    protected static boolean wasEditing = false;

    protected final TreeCanvas canvas;
    protected int selectedId = 0;
    protected double dragDistance;
    private double scrolledSteps;
    private boolean refreshRequested = false;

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

    public static MutableComponent text(String key, Object ... args) {return Component.translatable("gui."+Incarna.MOD_ID+".mutation_tree."+key, args);}

    public abstract MutationTree getTree();
    protected abstract SidePanel<?> getPanel();
    public int getSelectedId() {return selectedId;}
    public MutableComponent getPathName(TreePath path) {return Component.literal(this.getTree().getNode(path.from()).name() + " – " + this.getTree().getNode(path.to()).name());}

    // ----- widgets -----

    protected Button addIconButton(int x, String name, String icon, Runnable onPress)
    {
        return this.addRenderableWidget(Button.builder(Component.literal(icon), button -> onPress.run()).bounds(x, 2, ICON_BUTTON_WIDTH, 20).tooltip(Tooltip.create(text(name))).build());
    }

    //the panel adds its widgets
    @Override public <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget) {return super.addRenderableWidget(widget);}
    @Override public <T extends Renderable> T addRenderableOnly(T renderable) {return super.addRenderableOnly(renderable);}

    //the widgets can't be replaced while one of them is handling a click : it is done just before the next frame
    public void requestRefresh() {this.refreshRequested = true;}
    protected void refresh() {this.rebuildWidgets();}
    @Override protected void setInitialFocus() {}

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

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        if (refreshRequested)
        {
            this.refreshRequested = false;
            this.refresh();
        }

        TreeCanvas.Target target = this.getTarget(mouseX, mouseY);
        canvas.startDrawing(graphics);
        this.drawTree(graphics, target, mouseX, mouseY);
        canvas.endDrawing(graphics);
        this.drawHint(graphics, this.getHint(target, mouseX, mouseY));

        graphics.fill(0, 0, this.width, TOOLBAR_HEIGHT, BAR_COLOR);
        graphics.fill(0, TOOLBAR_HEIGHT - 1, this.width, TOOLBAR_HEIGHT, BAR_BORDER_COLOR);
        graphics.fill(this.width - PANEL_WIDTH, TOOLBAR_HEIGHT, this.width, this.height, BAR_COLOR);
        graphics.fill(this.width - PANEL_WIDTH, TOOLBAR_HEIGHT - 1, this.width - PANEL_WIDTH + 1, this.height, BAR_BORDER_COLOR);
        super.extractRenderState(graphics, mouseX, mouseY, delta);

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
