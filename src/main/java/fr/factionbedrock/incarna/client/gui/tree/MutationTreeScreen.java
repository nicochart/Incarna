package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.packet.MutationTreeC2SData;
import fr.factionbedrock.incarna.tree.*;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

//The mutation tree of the world. Everybody can look at it, players with cheats can edit it
public class MutationTreeScreen extends Screen
{
    public enum Tool {NONE, ADD_START, ADD_GROUP, ADD_PATH, CUT_PATHS}
    private enum Drag {NONE, VIEW, BOX, PATH, MUTATION}

    private static final int TOOLBAR_HEIGHT = 24;
    private static final int PANEL_WIDTH = 140;
    private static final int BAR_COLOR = 0xFF20232A;
    private static final int BAR_BORDER_COLOR = 0xFF3B414D;
    private static final int HINT_COLOR = 0xFFB4BCCB;
    //a new starting point takes the first one that isn't used yet
    private static final List<DyeColor> START_COLORS = List.of(DyeColor.LIME, DyeColor.ORANGE, DyeColor.PURPLE, DyeColor.LIGHT_BLUE, DyeColor.YELLOW, DyeColor.RED, DyeColor.PINK, DyeColor.CYAN);

    //kept if something else than the player closes the screen (death for example)
    @Nullable private static MutationTree unsavedTree;

    private final boolean editable;
    private final TreeCanvas canvas;
    private final TreeHistory history;
    private TreeChecker checker;
    private MutationTree savedTree = ServerLoadedTree.TREE;
    @Nullable private MutationTree sentTree;
    private boolean savedBySomeoneElse = false;

    private TreePanel panel;
    private Button undoButton, redoButton, saveButton;
    private boolean refreshRequested = false, focusNameField = false;

    private int selectedId = 0;
    private Tool tool = Tool.NONE;
    private Drag drag = Drag.NONE;
    private double dragDistance, grabX, grabY, scrolledSteps;
    private int newPathNodeId = 0; //where the path being drawn starts, 0 if there is none

    public MutationTreeScreen(Player player)
    {
        super(text("title"));
        this.editable = PlayerHelper.canEditMutationTree(player);
        this.canvas = new TreeCanvas(editable);
        this.history = new TreeHistory(editable && unsavedTree != null ? unsavedTree : savedTree);
        this.onTreeChanged();
    }

    public static MutableComponent text(String key, Object ... args) {return Component.translatable("gui."+Incarna.MOD_ID+".mutation_tree."+key, args);}
    public static void forgetUnsavedTree() {unsavedTree = null;}

    public MutationTree getTree() {return history.getTree();}
    public TreeChecker getChecker() {return checker;}
    public int getSelectedId() {return selectedId;}
    public Tool getTool() {return tool;}

    @Nullable public Mutation getMutation(int id)
    {
        TreeNode group = this.getTree().getGroupOf(id);
        return group == null ? null : group.getMutation(id);
    }

    public MutableComponent getPathName(TreePath path) {return Component.literal(this.getTree().getNode(path.from()).name() + " – " + this.getTree().getNode(path.to()).name());}

    // ----- widgets -----

    @Override protected void init()
    {
        canvas.setArea(0, TOOLBAR_HEIGHT, editable ? this.width - PANEL_WIDTH : this.width, this.height);

        int x = 2;
        if (editable)
        {
            x = this.addToolButton(x, "add_start", Tool.ADD_START);
            x = this.addToolButton(x, "add_group", Tool.ADD_GROUP);
            x = this.addToolButton(x, "add_path", Tool.ADD_PATH);
            this.undoButton = this.addIconButton(x, "undo", "←", this::undo);
            this.redoButton = this.addIconButton(x + 20, "redo", "→", this::redo);
            x += 42;
        }
        this.addIconButton(x, "show_everything", "◎", canvas::showEverything);

        if (editable)
        {
            int saveWidth = Math.max(this.font.width(text("save")), this.font.width(text("saved"))) + 10;
            this.saveButton = this.addRenderableWidget(Button.builder(text("save"), button -> this.save(false)).bounds(this.width - saveWidth - 2, 2, saveWidth, 20).tooltip(Tooltip.create(text("save.tooltip"))).build());
            this.panel = new TreePanel(this, this.width - PANEL_WIDTH + 6, TOOLBAR_HEIGHT + 6, PANEL_WIDTH - 12, this.height - 4);
        }
    }

    private int addToolButton(int x, String name, Tool tool)
    {
        int buttonWidth = this.font.width(text(name)) + 10;
        Button toolButton = this.addRenderableWidget(Button.builder(text(name), button -> this.toggleTool(tool)).bounds(x, 2, buttonWidth, 20).tooltip(Tooltip.create(text(name + ".tooltip"))).build());
        toolButton.setOverrideRenderHighlightedSprite(() -> toolButton.isHoveredOrFocused() || this.tool == tool);
        return x + buttonWidth + 2;
    }

    private Button addIconButton(int x, String name, String icon, Runnable onPress)
    {
        return this.addRenderableWidget(Button.builder(Component.literal(icon), button -> onPress.run()).bounds(x, 2, 20, 20).tooltip(Tooltip.create(text(name))).build());
    }

    //TreePanel adds its widgets
    @Override public <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget) {return super.addRenderableWidget(widget);}

    //the widgets can't be replaced while one of them is handling a click : it is done just before the next frame
    public void requestRefresh() {this.refreshRequested = true;}

    private void refresh()
    {
        if (checker.getTree() != this.getTree()) {this.onTreeChanged();}
        this.rebuildWidgets();
        if (focusNameField && panel.getNameField() != null)
        {
            this.setInitialFocus(panel.getNameField());
            panel.getNameField().moveCursorToEnd(false);
            panel.getNameField().setHighlightPos(0);
        }
        this.refreshRequested = false;
        this.focusNameField = false;
    }

    @Override protected void setInitialFocus() {}

    // ----- changes -----

    private void change(MutationTree newTree, String action)
    {
        history.change(newTree, action);
        if (action.isEmpty()) {this.onTreeChanged();}
        else {canvas.setTree(newTree);} //typing a name or dragging a box : the tree is not checked each time
    }

    private void onTreeChanged()
    {
        this.checker = new TreeChecker(this.getTree());
        canvas.setTree(this.getTree());
        canvas.setChecker(checker);
        if (this.getTree().getNode(newPathNodeId) == null) {this.newPathNodeId = 0;}
    }

    public void changeNode(int id, UnaryOperator<TreeNode> change, String action)
    {
        TreeNode node = this.getTree().getNode(id);
        if (node != null) {this.change(this.getTree().withNode(change.apply(node)), action);}
    }

    public void changeMutation(int id, UnaryOperator<Mutation> change, String action)
    {
        this.changeNode(this.getTree().getGroupOf(id).id(), group ->
        {
            Mutation mutation = group.getMutation(id);
            return group.withMutation(change.apply(mutation), group.mutations().indexOf(mutation));
        }, action);
    }

    private TreeNode createNode(boolean isStart, double mouseX, double mouseY)
    {
        int id = this.getTree().nextId(), x = TreeCanvas.snapToGrid(canvas.toTreeX(mouseX)), y = TreeCanvas.snapToGrid(canvas.toTreeY(mouseY));
        if (!isStart) {return TreeNode.group(id, text("group.default_name").getString(), Identifier.withDefaultNamespace("chest"), x, y);}

        List<DyeColor> usedColors = this.getTree().getStarts().stream().map(TreeNode::color).toList();
        DyeColor color = START_COLORS.stream().filter(other -> !usedColors.contains(other)).findFirst().orElse(DyeColor.WHITE);
        return TreeNode.start(id, text("start.default_name").getString(), Identifier.withDefaultNamespace("grass_block"), x, y, color);
    }

    public void addMutation(int groupId)
    {
        int id = this.getTree().nextId();
        Mutation mutation = new Mutation(id, text("mutation.default_name").getString(), Incarna.id("experience_crystal"), List.of());
        this.changeNode(groupId, group -> group.withMutation(mutation, group.mutations().size()), "");
        this.select(id);
        this.focusNameField = true;
    }

    private void moveMutation(int id, double mouseX, double mouseY)
    {
        MutationTree tree = this.getTree();
        TreeNode group = tree.getGroupOf(id), newGroup = canvas.getNodeAt(mouseX, mouseY);
        if (group == null || newGroup == null || newGroup.isStart()) {return;}

        Mutation mutation = group.getMutation(id), mutationUnderMouse = newGroup.getMutation(canvas.getTarget(mouseX, mouseY).id());
        int index = mutationUnderMouse == null ? newGroup.mutations().size() : newGroup.mutations().indexOf(mutationUnderMouse);
        if (newGroup != group) {tree = tree.withNode(group.withoutMutation(id));}
        this.change(tree.withNode(newGroup.withMutation(mutation, index)), "");
        this.requestRefresh();
    }

    private boolean canAddPath(int from, int to) {return this.getTree().canBeLinked(from, to) && !this.getTree().areLinked(from, to);}

    private void addPath(int from, int to)
    {
        if (!this.canAddPath(from, to)) {return;}
        int id = this.getTree().nextId();
        this.change(this.getTree().withPath(from, to), "");
        this.select(id);
    }

    public void toggleCut(int pathId, int otherPathId)
    {
        this.change(this.getTree().withCut(pathId, otherPathId, !this.getTree().areCut(pathId, otherPathId)), "");
    }

    public void deleteSelection()
    {
        TreeNode group = this.getTree().getGroupOf(selectedId);
        if (group != null)
        {
            this.changeNode(group.id(), node -> node.withoutMutation(selectedId), "");
            this.select(group.id());
            return;
        }
        this.change(this.getTree().withoutNode(selectedId).withoutPath(selectedId), "");
        this.select(0);
    }

    private void undo()
    {
        history.undo();
        this.onUndoOrRedo();
    }

    private void redo()
    {
        history.redo();
        this.onUndoOrRedo();
    }

    private void onUndoOrRedo()
    {
        this.onTreeChanged();
        MutationTree tree = this.getTree();
        boolean isSelectionGone = tree.getNode(selectedId) == null && tree.getPath(selectedId) == null && tree.getGroupOf(selectedId) == null;
        this.select(isSelectionGone ? 0 : selectedId);
    }

    public void pickIcon(Consumer<Identifier> onPick) {this.minecraft.gui.setScreen(new ItemPickerScreen(this, onPick));}

    // ----- selection and tools -----

    public void select(int id)
    {
        if (id != selectedId && tool == Tool.CUT_PATHS) {this.setTool(Tool.NONE);}
        this.selectedId = id;
        history.endAction();
        this.requestRefresh();
    }

    //selects something, and moves the view if it is outside
    public void show(int id)
    {
        TreePath path = this.getTree().getPath(id);
        TreeNode node = this.getTree().getNode(path == null ? id : path.from()), otherNode = path == null ? node : this.getTree().getNode(path.to());
        if (node != null && !(canvas.isVisible(node) && canvas.isVisible(otherNode))) {canvas.centerOn((node.x() + otherNode.x()) / 2.0D, (node.y() + otherNode.y()) / 2.0D);}
        this.select(id);
    }

    private void setTool(Tool tool)
    {
        this.tool = tool;
        this.newPathNodeId = 0;
    }

    public void toggleTool(Tool tool) {this.setTool(this.tool == tool ? Tool.NONE : tool);}

    // ----- mouse and keyboard -----

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (super.mouseClicked(event, doubleClick)) {return true;}
        if (!canvas.contains(event.x(), event.y())) {return false;}

        this.clearFocus();
        history.endAction();
        this.dragDistance = 0;
        this.drag = editable && event.button() == InputConstants.MOUSE_BUTTON_LEFT ? this.onTreeClicked(event.x(), event.y(), doubleClick) : Drag.VIEW;
        return true;
    }

    //returns what will be dragged if the mouse moves
    private Drag onTreeClicked(double mouseX, double mouseY, boolean doubleClick)
    {
        TreeCanvas.Target target = canvas.getTarget(mouseX, mouseY);
        TreeNode node = canvas.getNodeAt(mouseX, mouseY);

        if (tool == Tool.ADD_START || tool == Tool.ADD_GROUP)
        {
            TreeNode newNode = this.createNode(tool == Tool.ADD_START, mouseX, mouseY);
            this.change(this.getTree().withNode(newNode), "");
            this.setTool(Tool.NONE);
            this.select(newNode.id());
            this.focusNameField = true;
            return Drag.NONE;
        }
        if (tool == Tool.ADD_PATH)
        {
            if (node != null && newPathNodeId != 0 && newPathNodeId != node.id())
            {
                this.addPath(newPathNodeId, node.id());
                this.newPathNodeId = 0;
                return Drag.NONE;
            }
            this.newPathNodeId = node == null ? 0 : node.id();
            return node == null ? Drag.VIEW : Drag.PATH;
        }
        if (tool == Tool.CUT_PATHS && target.type() == TreeCanvas.TargetType.PATH)
        {
            if (target.id() == selectedId) {return Drag.VIEW;}
            this.toggleCut(selectedId, target.id());
            this.requestRefresh();
            return Drag.NONE;
        }

        switch (target.type())
        {
            case NODE ->
            {
                this.grabX = canvas.toTreeX(mouseX) - node.x();
                this.grabY = canvas.toTreeY(mouseY) - node.y();
                this.onBoxClicked(node.id(), doubleClick);
                return Drag.BOX;
            }
            case MUTATION ->
            {
                this.onBoxClicked(target.id(), doubleClick);
                return Drag.MUTATION;
            }
            case PATH_HANDLE ->
            {
                this.newPathNodeId = target.id();
                return Drag.PATH;
            }
            case ADD_MUTATION ->
            {
                this.addMutation(target.id());
                return Drag.NONE;
            }
            case PATH ->
            {
                this.select(target.id());
                return Drag.VIEW;
            }
            default -> {return Drag.VIEW;}
        }
    }

    //a double click on the same box lets the player type its name
    private void onBoxClicked(int id, boolean doubleClick)
    {
        boolean wasSelected = id == selectedId;
        this.select(id);
        this.focusNameField = doubleClick && wasSelected;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        this.dragDistance += Math.hypot(dx, dy);
        switch (drag)
        {
            case NONE -> {return super.mouseDragged(event, dx, dy);}
            case VIEW -> canvas.move(dx, dy);
            case BOX ->
            {
                int x = TreeCanvas.snapToGrid(canvas.toTreeX(event.x()) - grabX), y = TreeCanvas.snapToGrid(canvas.toTreeY(event.y()) - grabY);
                this.changeNode(selectedId, node -> node.withPos(x, y), "move");
            }
            default -> {}
        }
        return true;
    }

    //the mouse can move a little during a simple click
    private boolean hasMoved() {return dragDistance > 4.0D;}

    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        Drag finishedDrag = this.drag;
        boolean hasMoved = this.hasMoved();
        this.drag = Drag.NONE;
        history.endAction();

        if (finishedDrag == Drag.VIEW && !hasMoved && editable) {this.onClickReleased(event);}
        if (finishedDrag == Drag.MUTATION && hasMoved) {this.moveMutation(selectedId, event.x(), event.y());}
        if (finishedDrag == Drag.PATH) {this.onNewPathReleased(event.x(), event.y(), hasMoved);}
        return super.mouseReleased(event);
    }

    //click without moving the view : a left click on nothing unselects, a right click leaves the tool
    private void onClickReleased(MouseButtonEvent event)
    {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {this.setTool(Tool.NONE);}
        else if (canvas.getTarget(event.x(), event.y()) == TreeCanvas.Target.NOTHING && tool == Tool.NONE) {this.select(0);}
    }

    private void onNewPathReleased(double mouseX, double mouseY, boolean hasMoved)
    {
        if (newPathNodeId == 0) {return;}
        TreeNode node = canvas.getNodeAt(mouseX, mouseY);
        if (node != null && node.id() == newPathNodeId || !hasMoved)
        {
            this.tool = Tool.ADD_PATH; //simple click : the next click chooses the other box
            return;
        }

        if (node != null) {this.addPath(newPathNodeId, node.id());}
        else if (canvas.contains(mouseX, mouseY))
        {
            //released on nothing : new group at the end of the path
            TreeNode newGroup = this.createNode(false, mouseX, mouseY);
            this.change(this.getTree().withNode(newGroup).withPath(newPathNodeId, newGroup.id()), "");
            this.select(newGroup.id());
            this.focusNameField = true;
        }
        this.newPathNodeId = 0;
    }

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
        if (event.isEscape() && tool != Tool.NONE)
        {
            this.setTool(Tool.NONE);
            return true;
        }
        if (editable && event.hasControlDownWithQuirk())
        {
            switch (event.shortcutKey())
            {
                case 'z' -> {if (event.hasShiftDown()) {this.redo();} else {this.undo();} return true;}
                case 'y' -> {this.redo(); return true;}
                case 's' -> {this.save(false); return true;}
                default -> {}
            }
        }
        if (super.keyPressed(event)) {return true;}
        if (this.getFocused() instanceof EditBox) {return false;}

        if (editable && event.key() == InputConstants.KEY_DELETE)
        {
            this.deleteSelection();
            return true;
        }
        if (IncarnaKeyBinds.TREE_KEY.matches(event))
        {
            this.onClose();
            return true;
        }
        return false;
    }

    // ----- drawing -----

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        if (refreshRequested) {this.refresh();}

        TreeCanvas.Target target = drag == Drag.VIEW || drag == Drag.BOX ? TreeCanvas.Target.NOTHING : canvas.getTarget(mouseX, mouseY);
        int hoveredRowTargetId = editable ? panel.getHoveredTargetId() : 0;
        if (hoveredRowTargetId != 0) {target = new TreeCanvas.Target(TreeCanvas.TargetType.NODE, hoveredRowTargetId);}

        int shownId = newPathNodeId != 0 ? newPathNodeId : selectedId;
        canvas.startDrawing(graphics);
        canvas.drawPaths(graphics, shownId, target);
        if (newPathNodeId != 0 && canvas.contains(mouseX, mouseY)) {this.drawNewPath(graphics, mouseX, mouseY);}
        canvas.drawNodes(graphics, shownId, target);
        if (canvas.contains(mouseX, mouseY)) {this.drawTool(graphics, mouseX, mouseY);}
        canvas.endDrawing(graphics);
        this.drawHint(graphics, target, canvas.getNodeAt(mouseX, mouseY));

        graphics.fill(0, 0, this.width, TOOLBAR_HEIGHT, BAR_COLOR);
        graphics.fill(0, TOOLBAR_HEIGHT - 1, this.width, TOOLBAR_HEIGHT, BAR_BORDER_COLOR);
        if (editable)
        {
            graphics.fill(this.width - PANEL_WIDTH, TOOLBAR_HEIGHT, this.width, this.height, BAR_COLOR);
            graphics.fill(this.width - PANEL_WIDTH, TOOLBAR_HEIGHT - 1, this.width - PANEL_WIDTH + 1, this.height, BAR_BORDER_COLOR);
            undoButton.active = history.canUndo();
            redoButton.active = history.canRedo();
            saveButton.active = this.hasUnsavedChanges();
            saveButton.setMessage(text(saveButton.active ? "save" : "saved"));
        }
        else {graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);}
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        if (canvas.contains(mouseX, mouseY) && drag == Drag.NONE) {this.drawTooltip(graphics, target, mouseX, mouseY);}
    }

    private void drawNewPath(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        TreeNode node = canvas.getNodeAt(mouseX, mouseY);
        boolean isImpossible = node != null && node.id() != newPathNodeId && !this.canAddPath(newPathNodeId, node.id());
        canvas.drawNewPath(graphics, this.getTree().getNode(newPathNodeId), mouseX, mouseY, isImpossible ? TreeCanvas.CUT_COLOR : TreeCanvas.SELECTED_COLOR);
    }

    private void drawTool(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (tool == Tool.ADD_START || tool == Tool.ADD_GROUP)
        {
            canvas.drawGhost(graphics, this.createNode(tool == Tool.ADD_START, mouseX, mouseY));
        }
        if (drag == Drag.MUTATION && this.hasMoved() && this.getMutation(selectedId) != null)
        {
            graphics.fakeItem(TreeCanvas.getIcon(this.getMutation(selectedId).icon()), (int) canvas.toTreeX(mouseX) - 8, (int) canvas.toTreeY(mouseY) - 8);
        }
    }

    private void drawHint(GuiGraphicsExtractor graphics, TreeCanvas.Target target, @Nullable TreeNode node)
    {
        if (this.getTree().nodes().isEmpty() && tool == Tool.NONE)
        {
            int centerX = (editable ? this.width - PANEL_WIDTH : this.width) / 2, y = this.height / 2 - 10;
            for (FormattedCharSequence line : this.font.split(text(editable ? "empty.hint" : "empty.not_editable"), 180))
            {
                graphics.centeredText(this.font, line, centerX, y, HINT_COLOR);
                y += 11;
            }
            return;
        }

        String hint = switch (tool)
        {
            case ADD_START, ADD_GROUP -> "hint.place";
            case CUT_PATHS -> "hint.cut";
            case ADD_PATH -> newPathNodeId == 0 ? "hint.path_from" : "hint.path_to";
            case NONE ->
            {
                if (newPathNodeId != 0) {yield "hint.path_release";}
                if (drag == Drag.MUTATION && this.hasMoved()) {yield "hint.mutation";}
                yield target.type() == TreeCanvas.TargetType.PATH_HANDLE ? "hint.path_handle" : "hint.move";
            }
        };
        if (newPathNodeId != 0 && node != null && node.id() != newPathNodeId && !this.canAddPath(newPathNodeId, node.id())) {hint = this.getTree().areLinked(newPathNodeId, node.id()) ? "hint.already_linked" : "hint.two_starts";}
        List<FormattedCharSequence> lines = this.font.split(text(hint), (editable ? this.width - PANEL_WIDTH : this.width) - 8);
        int y = this.height - 10 * lines.size();
        graphics.fill(0, y - 3, lines.stream().mapToInt(this.font::width).max().orElse(0) + 8, this.height, BAR_COLOR);
        for (FormattedCharSequence line : lines)
        {
            graphics.text(this.font, line, 4, y, HINT_COLOR, false);
            y += 10;
        }
    }

    private void drawTooltip(GuiGraphicsExtractor graphics, TreeCanvas.Target target, int mouseX, int mouseY)
    {
        if (target.type() != TreeCanvas.TargetType.NOTHING) {graphics.requestCursor(CursorTypes.POINTING_HAND);}
        List<Component> lines = new ArrayList<>();
        if (target.type() == TreeCanvas.TargetType.MUTATION)
        {
            Mutation mutation = this.getMutation(target.id());
            lines.add(Component.literal(mutation.name()));
            for (String power : mutation.powers()) {lines.add(TreePanel.getPowerName(power).append(" – ").append(TreePanel.getPowerDescription(power)).withStyle(ChatFormatting.GRAY));}
        }
        if (target.type() == TreeCanvas.TargetType.PATH && tool != Tool.CUT_PATHS && this.getTree().hasCuts(target.id()))
        {
            lines.add(text("path.cuts"));
            for (TreePath path : this.getTree().paths())
            {
                if (this.getTree().areCut(path.id(), target.id())) {lines.add(Component.empty().append(TreeCanvas.SCISSORS).append(" ").append(this.getPathName(path)).withColor(TreeCanvas.CUT_COLOR));}
            }
        }
        List<FormattedCharSequence> wrappedLines = lines.stream().flatMap(line -> this.font.split(line, 200).stream()).toList();
        if (!lines.isEmpty()) {graphics.setTooltipForNextFrame(wrappedLines, mouseX, mouseY);}
    }

    // ----- saving -----

    private boolean hasUnsavedChanges() {return editable && !this.getTree().equals(savedTree);}

    @Override public void tick()
    {
        if (savedTree == ServerLoadedTree.TREE) {return;}

        //the tree of the world has changed : saved by this player, or by someone else
        boolean hadUnsavedChanges = this.hasUnsavedChanges();
        this.savedTree = ServerLoadedTree.TREE;
        if (savedTree.equals(sentTree)) {this.sentTree = null;}
        else if (hadUnsavedChanges) {this.savedBySomeoneElse = this.hasUnsavedChanges();}
        else
        {
            history.reset(savedTree);
            this.onUndoOrRedo();
        }
    }

    private void save(boolean thenClose)
    {
        if (!this.hasUnsavedChanges()) {return;}
        if (savedBySomeoneElse)
        {
            this.minecraft.gui.setScreen(new ConfirmScreen(replace ->
            {
                this.savedBySomeoneElse = !replace;
                this.minecraft.gui.setScreen(this);
                if (replace) {this.save(thenClose);}
            }, text("replace"), text("replace.question"), text("replace.confirm"), CommonComponents.GUI_CANCEL));
            return;
        }

        this.sentTree = this.getTree();
        ClientPlayNetworking.send(new MutationTreeC2SData(sentTree));
        if (thenClose) {this.close();}
    }

    private void close()
    {
        this.minecraft.gui.setScreen(null);
        forgetUnsavedTree();
    }

    @Override public void onClose()
    {
        if (this.hasUnsavedChanges()) {this.minecraft.gui.setScreen(new UnsavedChangesScreen());}
        else {this.close();}
    }

    @Override public void removed()
    {
        if (editable) {unsavedTree = this.hasUnsavedChanges() ? this.getTree() : null;}
    }

    private class UnsavedChangesScreen extends ConfirmScreen
    {
        public UnsavedChangesScreen()
        {
            super(save -> {if (save) {MutationTreeScreen.this.save(true);} else {MutationTreeScreen.this.close();}}, text("unsaved"), text("unsaved.question"), text("save"), text("unsaved.forget"));
        }

        @Override protected void addButtons(LinearLayout buttons)
        {
            buttons.addChild(Button.builder(yesButtonComponent, button -> callback.accept(true)).width(90).build());
            buttons.addChild(Button.builder(noButtonComponent, button -> callback.accept(false)).width(110).build());
            buttons.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.goBack()).width(80).build());
        }

        //Escape must not lose the changes
        @Override public boolean keyPressed(KeyEvent event)
        {
            if (!event.isEscape()) {return super.keyPressed(event);}
            this.goBack();
            return true;
        }

        private void goBack() {this.minecraft.gui.setScreen(MutationTreeScreen.this);}
    }
}
