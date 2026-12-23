package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;

//Small scrollable list of lines to click
public class RowList extends ObjectSelectionList<RowList.Row>
{
    private static final int BACKGROUND_COLOR = 0xFF16181D;
    private static final int BORDER_COLOR = 0xFF3B414D;

    public RowList(int x, int y, int width, int height)
    {
        super(Minecraft.getInstance(), width, height, y, 12);
        this.setX(x);
    }

    public void addRow(Row row)
    {
        row.lines = minecraft.font.split(row.text, this.getRowWidth() - row.getTextX() - 2);
        this.addEntry(row, Math.max(row.icon == null ? 13 : 18, row.lines.size() * 9 + 4));
    }

    //what the row under the mouse is about, 0 if there is none
    public int getHoveredTargetId() {return this.getHovered() == null ? 0 : this.getHovered().targetId;}

    @Override public int getRowLeft() {return this.getX() + 1;}
    @Override public int getRowWidth() {return this.getWidth() - 8;}
    @Override protected int scrollBarX() {return this.getRight() - this.scrollbarWidth();}
    @Override protected boolean entriesCanBeSelected() {return this.isFocused() && minecraft.getLastInputType().isKeyboard();}
    @Override protected void extractListSeparators(GuiGraphicsExtractor graphics) {}

    @Override protected void extractListBackground(GuiGraphicsExtractor graphics)
    {
        graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), BACKGROUND_COLOR);
        graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), BORDER_COLOR);
    }

    public static class Row extends ObjectSelectionList.Entry<Row>
    {
        private static final int CHECKED_COLOR = 0xFF7FD36B;

        private final Component text;
        private final Runnable onClick;
        private List<FormattedCharSequence> lines = List.of();
        private int targetId = 0;
        @Nullable private Component tooltip;
        @Nullable private ItemStack icon;
        @Nullable private BooleanSupplier checked;

        public Row(Component text, Runnable onClick)
        {
            this.text = text;
            this.onClick = onClick;
        }

        public Row target(int targetId) {this.targetId = targetId; return this;}
        public Row tooltip(Component tooltip) {this.tooltip = tooltip; return this;}
        public Row icon(ItemStack icon) {this.icon = icon; return this;}
        public Row checkBox(BooleanSupplier checked) {this.checked = checked; return this;}

        private int getTextX() {return icon != null ? 21 : checked != null ? 14 : 3;}

        @Override public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta)
        {
            Font font = Minecraft.getInstance().font;
            if (hovered)
            {
                graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), 0x28FFFFFF);
                graphics.requestCursor(CursorTypes.POINTING_HAND);
                if (tooltip != null) {graphics.setTooltipForNextFrame(font.split(tooltip, 170), mouseX, mouseY);}
            }

            if (icon != null) {graphics.fakeItem(icon, this.getX() + 2, this.getY() + 1);}
            if (checked != null)
            {
                int color = checked.getAsBoolean() ? CHECKED_COLOR : 0xFF667083;
                graphics.outline(this.getX() + 2, this.getY() + 2, 9, 9, color);
                if (checked.getAsBoolean()) {graphics.fill(this.getX() + 4, this.getY() + 4, this.getX() + 9, this.getY() + 9, color);}
            }

            int textY = this.getY() + (this.getHeight() - lines.size() * 9) / 2 + 1;
            for (FormattedCharSequence line : lines)
            {
                graphics.text(font, line, this.getX() + this.getTextX(), textY, 0xFFFFFFFF, false);
                textY += 9;
            }
        }

        @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
        {
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            onClick.run();
            return true;
        }

        @Override public boolean keyPressed(KeyEvent event)
        {
            if (event.isSelection()) {onClick.run();}
            return event.isSelection();
        }

        @Override public Component getNarration() {return text;}
    }
}
