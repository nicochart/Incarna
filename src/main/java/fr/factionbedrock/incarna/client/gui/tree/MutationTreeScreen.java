package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.InputConstants;
import fr.factionbedrock.incarna.client.gui.power.PowerListScreen;
import fr.factionbedrock.incarna.packet.MutationTreeC2SData;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.tree.*;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

//The editor of the mutation tree of the world, for players with cheats
public class MutationTreeScreen extends TreeScreen
{
    public enum Tool {NONE, ADD_START, ADD_GROUP, ADD_PATH, CUT_PATHS}
    private enum Drag {NONE, VIEW, BOX, PATH, MUTATION}
    private record UnsavedTree(MutationTree tree, MutationTree baseTree) {}

    public static final Component NO_RIGHTS = text("hint.no_rights").withColor(TreeCanvas.CUT_COLOR);
    private static final int WIDTH_FOR_LARGE_BUTTONS = 390; //in the toolbar

    //a new starting point takes the first one that isn't used yet
    private static final List<DyeColor> START_COLORS = List.of(DyeColor.LIME, DyeColor.ORANGE, DyeColor.PURPLE, DyeColor.LIGHT_BLUE, DyeColor.YELLOW, DyeColor.RED, DyeColor.PINK, DyeColor.CYAN);

    //for each world, what the server hasn't saved. Kept if something else than the player closes the screen (death, lost connection)
    private static final Map<Long, UnsavedTree> UNSAVED_TREES = new HashMap<>();
    private static long worldSeed; //the address of a server can change, not its seed

    private final TreeHistory history;
    private TreeChecker checker;
    private MutationTree savedTree = ServerLoadedTree.TREE;
    private MutationTree baseTree; //the saved tree when the changes began. If savedTree is another one, someone else has saved it
    @Nullable private MutationTree sentTree;

    private TreePanel panel;
    private Button undoButton, redoButton, saveButton;
    private int selectedMutationId = 0; //in the selected group
    private boolean focusNameField = false, focusSearchField = false;

    private Tool tool = Tool.NONE;
    private Drag drag = Drag.NONE;
    private double grabX, grabY;
    private int newPathNodeId = 0; //where the path being drawn starts, 0 if there is none

    public MutationTreeScreen()
    {
        super(new TreeCanvas(true));
        wasEditing = true;
        UnsavedTree unsavedTree = UNSAVED_TREES.getOrDefault(worldSeed, new UnsavedTree(savedTree, savedTree));
        this.history = new TreeHistory(unsavedTree.tree());
        this.baseTree = unsavedTree.baseTree();
        this.onTreeChanged();
    }

    //from the screen of the players
    public MutationTreeScreen(TreeCanvas previousCanvas, int selectedId)
    {
        this();
        canvas.copyView(previousCanvas);
        this.select(this.getTree().getNode(selectedId) == null ? 0 : selectedId);
    }

    public static void onJoinWorld(long seed)
    {
        worldSeed = seed;
        wasEditing = false;
    }

    public static boolean hasUnsavedTree() {return UNSAVED_TREES.containsKey(worldSeed);}

    //the answer of the server can arrive after the screen is closed
    public static void onTreeReceived()
    {
        if (hasUnsavedTree() && UNSAVED_TREES.get(worldSeed).tree().equals(ServerLoadedTree.TREE)) {UNSAVED_TREES.remove(worldSeed);}
    }

    @Override public MutationTree getTree() {return history.getTree();}
    @Override protected SidePanel<?> getPanel() {return panel;}
    public TreeChecker getChecker() {return checker;}
    public Tool getTool() {return tool;}

    // ----- widgets -----

    @Override protected void init()
    {
        canvas.setArea(0, TOOLBAR_HEIGHT, this.width - this.getPanelWidth(), this.height);

        int x = 2;
        x = this.addToolButton(x, "add_start", Tool.ADD_START);
        x = this.addToolButton(x, "add_group", Tool.ADD_GROUP);
        x = this.addToolButton(x, "add_path", Tool.ADD_PATH);

        int saveWidth = Math.max(this.font.width(text("save")), this.font.width(text("saved"))) + 10, playX = this.width - saveWidth - ICON_BUTTON_WIDTH - 3;
        this.saveButton = this.addRenderableWidget(Button.builder(text("save"), button -> this.save(() -> {})).bounds(this.width - saveWidth - 2, 2, saveWidth, 20).tooltip(Tooltip.create(text("save.tooltip"))).build());
        this.addIconButton(playX, "play", "▶", () -> this.leave(() -> new PlayerTreeScreen(canvas, selectedId)));

        int listsEnd = playX - 3 * ICON_BUTTON_WIDTH - 2; //three small buttons come after them
        x = this.addListButton(x, "mutations", "⚗", listsEnd - x - ICON_BUTTON_WIDTH - 2, () -> new MutationListScreen(this));
        x = this.addListButton(x, "powers", "⚡", listsEnd - x, () -> new PowerListScreen(this));
        this.undoButton = this.addIconButton(x, "undo", "←", this::undo);
        this.redoButton = this.addIconButton(x + ICON_BUTTON_WIDTH, "redo", "→", this::redo);
        this.addIconButton(x + 2 * ICON_BUTTON_WIDTH, "show_everything", "◎", canvas::showEverything);

        TreePanel previousPanel = panel;
        this.panel = new TreePanel(this, this.width - this.getPanelWidth() + 6, TOOLBAR_HEIGHT + 6, this.getPanelWidth() - 12, this.height - 4);
        if (previousPanel != null) {panel.keepPlaceOf(previousPanel);}
    }

    private int addToolButton(int x, String name, Tool tool)
    {
        boolean isSmall = this.width < WIDTH_FOR_LARGE_BUTTONS;
        Component fullName = isSmall ? text(name) : Component.literal("+ ").append(text(name));
        int buttonWidth = this.font.width(fullName) + (isSmall ? 4 : 10);
        Button toolButton = this.addRenderableWidget(Button.builder(fullName, button -> this.toggleTool(tool)).bounds(x, 2, buttonWidth, 20).tooltip(Tooltip.create(text(name + ".tooltip"))).build());
        toolButton.setOverrideRenderHighlightedSprite(() -> toolButton.isHoveredOrFocused() || this.tool == tool);
        return x + buttonWidth + 2;
    }

    //only an icon if there is not enough room for its name
    private int addListButton(int x, String name, String icon, int maxWidth, Supplier<Screen> screen)
    {
        Component fullName = Component.literal(icon + " ").append(text(name));
        boolean isSmall = this.font.width(fullName) + 10 > maxWidth;
        int buttonWidth = isSmall ? ICON_BUTTON_WIDTH : this.font.width(fullName) + 10;
        this.addRenderableWidget(Button.builder(isSmall ? Component.literal(icon) : fullName, button -> this.minecraft.gui.setScreen(screen.get())).bounds(x, 2, buttonWidth, 20).tooltip(Tooltip.create(text(name + ".tooltip"))).build());
        return x + buttonWidth + 2;
    }

    @Override protected void refresh()
    {
        if (checker.getTree() != this.getTree()) {this.onTreeChanged();}
        super.refresh();
        if (focusNameField && panel.getNameField() != null) {this.focusText(panel.getNameField());}
        if (focusSearchField && panel.getSearchField() != null)
        {
            panel.getSearchField().setValue("");
            this.focusText(panel.getSearchField());
        }
        this.focusNameField = false;
        this.focusSearchField = false;
    }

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

    public void changeLevels(UnaryOperator<LevelSettings> change, String action) {this.change(this.getTree().withLevels(change.apply(this.getTree().levels())), action);}
    public void changeMutation(Mutation newMutation, String action) {this.change(this.getTree().withMutation(newMutation), action);}
    public void deleteMutation(int id) {this.change(this.getTree().withoutMutation(id), "");}
    public void changeComposedPower(ComposedPower newPower, String action) {this.change(this.getTree().withComposedPower(newPower), action);}
    public void deleteComposedPower(int id) {this.change(this.getTree().withoutComposedPower(id), "");}

    private TreeNode createNode(boolean isStart, double mouseX, double mouseY)
    {
        int id = this.getTree().nextId(), x = TreeCanvas.snapToGrid(canvas.toTreeX(mouseX)), y = TreeCanvas.snapToGrid(canvas.toTreeY(mouseY));
        if (!isStart) {return TreeNode.group(id, text("group.default_name").getString(), Identifier.withDefaultNamespace("chest"), x, y);}

        List<DyeColor> usedColors = this.getTree().getStarts().stream().map(TreeNode::color).toList();
        DyeColor color = START_COLORS.stream().filter(other -> !usedColors.contains(other)).findFirst().orElse(DyeColor.WHITE);
        return TreeNode.start(id, text("start.default_name").getString(), Identifier.withDefaultNamespace("grass_block"), x, y, color);
    }

    //from the selected group to the one under the mouse, or to another place in the same group
    private void moveMutation(int mutationId, double mouseX, double mouseY)
    {
        MutationTree tree = this.getTree();
        TreeNode group = tree.getNode(selectedId), newGroup = canvas.getNodeAt(mouseX, mouseY);
        if (group == null || newGroup == null || newGroup.isStart()) {return;}

        int index = newGroup.mutations().indexOf(canvas.getTarget(mouseX, mouseY).mutationId());
        if (newGroup != group) {tree = tree.withNode(group.withoutMutation(mutationId));}
        this.change(tree.withNode(newGroup.withMutation(mutationId, index == -1 ? newGroup.mutations().size() : index)), "");
        this.select(newGroup.id());
        this.selectMutation(mutationId);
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
        this.change(this.getTree().withoutNode(selectedId).withoutPath(selectedId), "");
        this.select(0);
    }

    public boolean canUndo() {return history.canUndo();}
    public boolean canRedo() {return history.canRedo();}
    public void endAction() {history.endAction();}

    public void undo()
    {
        history.undo();
        this.onUndoOrRedo();
    }

    public void redo()
    {
        history.redo();
        this.onUndoOrRedo();
    }

    private void onUndoOrRedo()
    {
        this.onTreeChanged();
        boolean isSelectionGone = this.getTree().getNode(selectedId) == null && this.getTree().getPath(selectedId) == null;
        this.select(isSelectionGone ? 0 : selectedId);
    }

    public void openMutation(int id) {this.minecraft.gui.setScreen(new MutationScreen(this, this, id));} //id : 0 for a new one

    // ----- selection and tools -----

    @Override public void select(int id)
    {
        if (id != selectedId && tool == Tool.CUT_PATHS) {this.setTool(Tool.NONE);}
        history.endAction();
        this.selectMutation(0);
        super.select(id);
    }

    private void selectMutation(int id)
    {
        this.selectedMutationId = id;
        canvas.setSelectedMutation(id);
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
        this.drag = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? this.onTreeClicked(event.x(), event.y(), doubleClick) : Drag.VIEW;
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
                if (doubleClick && target.id() == selectedId && target.mutationId() == selectedMutationId)
                {
                    this.openMutation(target.mutationId());
                    return Drag.NONE;
                }
                this.select(target.id());
                this.selectMutation(target.mutationId());
                return Drag.MUTATION;
            }
            case PATH_HANDLE ->
            {
                this.newPathNodeId = target.id();
                return Drag.PATH;
            }
            case ADD_MUTATION ->
            {
                this.select(target.id());
                this.focusSearchField = true;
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

    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        Drag finishedDrag = this.drag;
        boolean hasMoved = this.hasMoved();
        this.drag = Drag.NONE;
        history.endAction();

        if (finishedDrag == Drag.VIEW && !hasMoved) {this.onClickReleased(event);}
        if (finishedDrag == Drag.MUTATION && hasMoved) {this.moveMutation(selectedMutationId, event.x(), event.y());}
        if (finishedDrag == Drag.PATH) {this.onNewPathReleased(event.x(), event.y(), hasMoved);}
        boolean isUsed = super.mouseReleased(event);

        //something that was found has been ticked : another search can begin
        EditBox searchField = panel.getSearchField();
        if (this.getFocused() instanceof RowList && searchField != null && !searchField.getValue().isEmpty()) {this.focusText(searchField);}
        return isUsed;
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

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (event.isEscape() && tool != Tool.NONE)
        {
            this.setTool(Tool.NONE);
            return true;
        }
        if (event.hasControlDownWithQuirk())
        {
            switch (event.shortcutKey())
            {
                case 'z' -> {if (event.hasShiftDown()) {this.redo();} else {this.undo();} return true;}
                case 'y' -> {this.redo(); return true;}
                case 's' -> {this.save(() -> {}); return true;}
                default -> {}
            }
        }
        if (super.keyPressed(event)) {return true;}
        if (this.getFocused() instanceof EditBox || event.key() != InputConstants.KEY_DELETE) {return false;}
        if (selectedMutationId == 0) {this.deleteSelection();}
        else
        {
            this.changeNode(selectedId, group -> group.withoutMutation(selectedMutationId), "");
            this.select(selectedId);
        }
        return true;
    }

    // ----- drawing -----

    @Override protected boolean isMouseBusy() {return drag != Drag.NONE;}
    @Override protected TreeCanvas.Target getTarget(int mouseX, int mouseY) {return drag == Drag.VIEW || drag == Drag.BOX ? TreeCanvas.Target.NOTHING : super.getTarget(mouseX, mouseY);}

    @Override protected void drawTree(GuiGraphicsExtractor graphics, TreeCanvas.Target target, int mouseX, int mouseY)
    {
        int shownId = newPathNodeId != 0 ? newPathNodeId : selectedId;
        canvas.drawPaths(graphics, shownId, target);
        if (newPathNodeId != 0 && canvas.contains(mouseX, mouseY)) {this.drawNewPath(graphics, mouseX, mouseY);}
        canvas.drawNodes(graphics, shownId, target);
        if (canvas.contains(mouseX, mouseY)) {this.drawTool(graphics, mouseX, mouseY);}

        this.updateButtons(undoButton, redoButton, saveButton);
    }

    public void updateButtons(Button undoButton, Button redoButton, Button saveButton)
    {
        boolean hasUnsavedChanges = this.hasUnsavedChanges();
        undoButton.active = this.canUndo();
        redoButton.active = this.canRedo();
        saveButton.active = hasUnsavedChanges && this.canSave();
        saveButton.setMessage(text(hasUnsavedChanges ? "save" : "saved"));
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
        Mutation draggedMutation = drag == Drag.MUTATION && this.hasMoved() ? this.getTree().getMutation(selectedMutationId) : null;
        if (draggedMutation != null) {graphics.fakeItem(TreeCanvas.getIcon(draggedMutation.icon()), (int) canvas.toTreeX(mouseX) - 8, (int) canvas.toTreeY(mouseY) - 8);}
    }

    @Override protected Component getHint(TreeCanvas.Target target, int mouseX, int mouseY)
    {
        if (!this.canSave()) {return NO_RIGHTS;}
        TreeNode node = canvas.getNodeAt(mouseX, mouseY);
        if (newPathNodeId != 0 && node != null && node.id() != newPathNodeId && !this.canAddPath(newPathNodeId, node.id())) {return text(this.getTree().areLinked(newPathNodeId, node.id()) ? "hint.already_linked" : "hint.two_starts");}
        return text(switch (tool)
        {
            case ADD_START, ADD_GROUP -> "hint.place";
            case CUT_PATHS -> "hint.cut";
            case ADD_PATH -> newPathNodeId == 0 ? "hint.path_from" : "hint.path_to";
            case NONE ->
            {
                if (this.getTree().nodes().isEmpty()) {yield "empty.hint";}
                if (newPathNodeId != 0) {yield "hint.path_release";}
                if (drag == Drag.MUTATION && this.hasMoved()) {yield "hint.mutation";}
                yield target.type() == TreeCanvas.TargetType.PATH_HANDLE ? "hint.path_handle" : "hint.move";
            }
        });
    }

    @Override protected List<Component> getTooltip(TreeCanvas.Target target)
    {
        if (tool == Tool.CUT_PATHS) {return List.of();}
        List<Component> lines = super.getTooltip(target);
        if (target.type() == TreeCanvas.TargetType.MUTATION) {lines.add(text("mutation.double_click").withStyle(ChatFormatting.DARK_GRAY));}
        return lines;
    }

    // ----- saving -----

    public boolean hasUnsavedChanges() {return !this.getTree().equals(savedTree);}
    public boolean canSave() {return PlayerHelper.canEditMutationTree(this.minecraft.player);} //the rights can be lost while editing

    @Override public void tick()
    {
        if (savedTree == ServerLoadedTree.TREE) {return;}

        //the tree of the world has changed : saved by this player, or by someone else
        boolean hadUnsavedChanges = this.hasUnsavedChanges(), isMine = ServerLoadedTree.TREE.equals(sentTree);
        this.savedTree = ServerLoadedTree.TREE;
        if (isMine) {this.sentTree = null;}
        else if (!hadUnsavedChanges)
        {
            history.reset(savedTree);
            this.onUndoOrRedo();
        }
        if (isMine || !this.hasUnsavedChanges()) {this.baseTree = savedTree;}
    }

    public void save(Runnable then)
    {
        if (!this.hasUnsavedChanges()) {return;}
        this.tick(); //the tree of the world may have changed while a question was asked
        if (!savedTree.equals(baseTree))
        {
            Screen previousScreen = this.minecraft.gui.screen() instanceof EditorSubScreen subScreen ? subScreen : this;
            this.minecraft.gui.setScreen(new ConfirmScreen(replace ->
            {
                if (replace) {this.baseTree = savedTree;}
                this.minecraft.gui.setScreen(previousScreen);
                if (replace) {this.save(then);}
            }, text("replace"), text("replace.question"), text("replace.confirm"), CommonComponents.GUI_CANCEL));
            return;
        }

        this.sentTree = this.getTree();
        ClientPlayNetworking.send(new MutationTreeC2SData(sentTree));
        then.run();
    }

    @Override public void onClose() {this.leave(() -> null);}

    private void leave(Supplier<Screen> nextScreen)
    {
        this.minecraft.gui.setScreen(this.hasUnsavedChanges() ? new UnsavedChangesScreen(nextScreen, this.canSave()) : nextScreen.get());
    }

    //what is kept stays in UNSAVED_TREES until the server has saved it
    private void leave(Supplier<Screen> nextScreen, boolean keepChanges, boolean canSave)
    {
        if (!keepChanges) {UNSAVED_TREES.remove(worldSeed);}
        if (keepChanges && canSave) {this.save(() -> this.minecraft.gui.setScreen(nextScreen.get()));}
        else {this.minecraft.gui.setScreen(nextScreen.get());}
    }

    @Override public void removed()
    {
        if (this.hasUnsavedChanges()) {UNSAVED_TREES.put(worldSeed, new UnsavedTree(this.getTree(), baseTree));}
        else {UNSAVED_TREES.remove(worldSeed);}
    }

    //without the rights, the changes can only wait for them
    private class UnsavedChangesScreen extends ConfirmScreen
    {
        public UnsavedChangesScreen(Supplier<Screen> nextScreen, boolean canSave)
        {
            super(keepChanges -> MutationTreeScreen.this.leave(nextScreen, keepChanges, canSave), text("unsaved"), text(canSave ? "unsaved.question" : "unsaved.no_rights"), text(canSave ? "save" : "unsaved.keep"), text(canSave ? "unsaved.forget" : "unsaved.discard"));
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
