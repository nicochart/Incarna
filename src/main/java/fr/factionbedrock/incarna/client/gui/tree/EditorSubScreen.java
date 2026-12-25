package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.PanelScreen;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

//A screen opened from the MutationTreeScreen. Everything is changed in the tree of the editor, which also undoes and saves
public abstract class EditorSubScreen extends PanelScreen
{
    private static final int AREA_COLOR = 0xFF15171C;
    private static final int MAX_BACK_BUTTON_WIDTH = 110;

    protected final MutationTreeScreen treeScreen;
    private final Screen previousScreen;
    protected Button undoButton, redoButton, saveButton;

    protected EditorSubScreen(Component title, MutationTreeScreen treeScreen, Screen previousScreen)
    {
        super(title);
        this.treeScreen = treeScreen;
        this.previousScreen = previousScreen;
    }

    public MutationTree getTree() {return treeScreen.getTree();}
    public void open(EditorSubScreen screen) {this.minecraft.gui.setScreen(screen);}

    //false if what is shown has been deleted
    protected boolean exists() {return true;}
    protected Component getShortTitle() {return this.getTitle();}
    private Screen getPreviousScreen() {return previousScreen instanceof EditorSubScreen screen && !screen.exists() ? screen.getPreviousScreen() : previousScreen;}

    // ----- toolbar -----

    protected void addToolbar()
    {
        Component backText = Component.literal("← ").append(this.getPreviousScreen() instanceof EditorSubScreen screen ? screen.getShortTitle() : text("tree"));
        int backWidth = Math.min(this.font.width(backText) + 10, MAX_BACK_BUTTON_WIDTH);
        this.addRenderableWidget(Button.builder(backText, button -> this.onClose()).bounds(2, 2, backWidth, 20).tooltip(Tooltip.create(this.getPreviousScreen().getTitle())).build());
        this.undoButton = this.addIconButton(backWidth + 4, "undo", "←", this::undo);
        this.redoButton = this.addIconButton(backWidth + 4 + ICON_BUTTON_WIDTH, "redo", "→", this::redo);
        int saveWidth = Math.max(this.font.width(text("save")), this.font.width(text("saved"))) + 10;
        this.saveButton = this.addRenderableWidget(Button.builder(text("save"), button -> treeScreen.save(() -> {})).bounds(this.width - saveWidth - 2, 2, saveWidth, 20).tooltip(Tooltip.create(text("save.tooltip"))).build());
    }

    private void undo()
    {
        treeScreen.undo();
        this.onTreeReplaced();
    }

    private void redo()
    {
        treeScreen.redo();
        this.onTreeReplaced();
    }

    //undone, redone, or saved by someone else : what is shown may have changed, or may not exist anymore
    protected void onTreeReplaced()
    {
        if (this.exists()) {this.requestRefresh();}
        else {this.onClose();}
    }

    @Override public void tick()
    {
        MutationTree previousTree = this.getTree();
        treeScreen.tick();
        if (this.getTree() != previousTree) {this.onTreeReplaced();}
    }

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (event.hasControlDownWithQuirk())
        {
            switch (event.shortcutKey())
            {
                case 'z' -> {if (event.hasShiftDown()) {this.redo();} else {this.undo();} return true;}
                case 'y' -> {this.redo(); return true;}
                case 's' -> {treeScreen.save(() -> {}); return true;}
                default -> {}
            }
        }
        return super.keyPressed(event);
    }

    // ----- closing -----

    @Override public void onClose()
    {
        treeScreen.endAction();
        treeScreen.requestRefresh();
        this.minecraft.gui.setScreen(this.getPreviousScreen());
    }

    @Override public void removed() {treeScreen.removed();}

    // ----- drawing -----

    protected abstract Component getHint();

    @Override protected void drawContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        graphics.fill(0, TOOLBAR_HEIGHT, this.width - this.getPanelWidth(), this.height, AREA_COLOR);
        FormattedCharSequence hint = this.font.split(this.getHint(), this.width - this.getPanelWidth() - 8).getFirst();
        graphics.fill(0, this.height - 13, this.font.width(hint) + 8, this.height, BAR_COLOR);
        graphics.text(this.font, hint, 4, this.height - 10, HINT_COLOR, false);

        undoButton.active = treeScreen.canUndo();
        redoButton.active = treeScreen.canRedo();
        saveButton.active = treeScreen.hasUnsavedChanges();
        saveButton.setMessage(text(saveButton.active ? "save" : "saved"));
    }
}
