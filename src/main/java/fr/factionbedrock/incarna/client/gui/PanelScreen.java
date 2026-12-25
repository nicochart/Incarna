package fr.factionbedrock.incarna.client.gui;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

//A screen with a toolbar at the top and a panel on the right
public abstract class PanelScreen extends Screen
{
    protected static final int TOOLBAR_HEIGHT = 24;
    protected static final int ICON_BUTTON_WIDTH = 18;
    protected static final int BAR_COLOR = 0xFF20232A;
    protected static final int HINT_COLOR = 0xFFB4BCCB;
    private static final int BAR_BORDER_COLOR = 0xFF3B414D;

    private boolean refreshRequested = false;

    protected PanelScreen(Component title) {super(title);}

    //wider when there is room for it
    protected int getPanelWidth() {return Math.clamp(this.width / 3, 140, 180);}

    public static MutableComponent text(String key, Object ... args) {return Component.translatable("gui."+Incarna.MOD_ID+".mutation_tree."+key, args);}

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

    //what is typed next replaces the text
    protected void focusText(EditBox field)
    {
        this.setInitialFocus(field);
        field.moveCursorToEnd(false);
        field.setHighlightPos(0);
    }

    //what is under the toolbar and the panel
    protected abstract void drawContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        if (refreshRequested)
        {
            this.refreshRequested = false;
            this.refresh();
        }

        this.drawContent(graphics, mouseX, mouseY);
        graphics.fill(0, 0, this.width, TOOLBAR_HEIGHT, BAR_COLOR);
        graphics.fill(0, TOOLBAR_HEIGHT - 1, this.width, TOOLBAR_HEIGHT, BAR_BORDER_COLOR);
        int panelX = this.width - this.getPanelWidth();
        graphics.fill(panelX, TOOLBAR_HEIGHT, this.width, this.height, BAR_COLOR);
        graphics.fill(panelX, TOOLBAR_HEIGHT - 1, panelX + 1, this.height, BAR_BORDER_COLOR);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
