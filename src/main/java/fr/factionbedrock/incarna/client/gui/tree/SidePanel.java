package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.PanelScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

//Right part of a PanelScreen : the widgets are added from top to bottom
public abstract class SidePanel<S extends PanelScreen>
{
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

    public static MutableComponent getPowerName(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power);}
    public static MutableComponent getPowerDescription(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power+".desc");}
}
