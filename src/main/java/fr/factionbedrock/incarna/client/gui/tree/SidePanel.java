package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.PanelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

//Right part of a PanelScreen : the widgets are added from top to bottom
public abstract class SidePanel<S extends PanelScreen>
{
    private static final int MAX_NAME_LENGTH = 32;

    protected final S screen;
    protected final Font font;
    protected final int x, width, bottom;
    protected int y;
    @Nullable private RowList list;

    protected SidePanel(S screen, int x, int y, int width, int bottom)
    {
        this.screen = screen;
        this.font = screen.getFont();
        this.x = x;
        this.y = y;
        this.width = width;
        this.bottom = bottom;
    }

    public int getHoveredTargetId() {return list == null ? 0 : list.getHoveredTargetId();}

    protected MultiLineTextWidget addText(Component text)
    {
        MultiLineTextWidget widget = screen.addRenderableWidget(new MultiLineTextWidget(x, y, text, font).setMaxWidth(width));
        this.y += widget.getHeight() + 5;
        return widget;
    }

    protected RowList addList(int listBottom)
    {
        this.list = screen.addRenderableWidget(new RowList(x, y, width, Math.max(20, listBottom - y)));
        return list;
    }

    protected Button addButton(Component text, int buttonY, Runnable onPress)
    {
        return screen.addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, buttonY, width, 20).build());
    }

    //a name is never empty
    protected EditBox addNameAndIcon(String name, Identifier icon, Consumer<String> onRename, Consumer<Identifier> onIconChange)
    {
        screen.addRenderableWidget(new IconButton(x, y, TreeCanvas.getIcon(icon), () -> Minecraft.getInstance().gui.setScreen(new ItemPickerScreen(screen, onIconChange))));
        EditBox nameField = screen.addRenderableWidget(new EditBox(font, x + 22, y, width - 22, 20, PanelScreen.text("name")));
        nameField.setMaxLength(MAX_NAME_LENGTH);
        nameField.setValue(name);
        nameField.setResponder(text -> {if (!text.isBlank()) {onRename.accept(text);}});
        this.y += 25;
        return nameField;
    }

    //for the boxes to tick
    public static <T> List<T> toggle(List<T> list, T element)
    {
        List<T> newList = new ArrayList<>(list);
        if (!newList.remove(element)) {newList.add(element);}
        return List.copyOf(newList);
    }

    public static MutableComponent getPowerName(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power);}
    public static MutableComponent getPowerDescription(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power+".desc");}

    private static class IconButton extends Button
    {
        private final ItemStack icon;

        public IconButton(int x, int y, ItemStack icon, Runnable onPress)
        {
            super(x, y, 20, 20, PanelScreen.text("pick_icon"), button -> onPress.run(), DEFAULT_NARRATION);
            this.icon = icon;
            this.setTooltip(Tooltip.create(this.getMessage()));
        }

        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            this.extractDefaultSprite(graphics);
            graphics.fakeItem(icon, this.getX() + 2, this.getY() + 2);
        }
    }
}
