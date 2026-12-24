package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

//Small scrollable list of lines to click
public class RowList extends ObjectSelectionList<RowList.Row>
{
    private static final int BACKGROUND_COLOR = 0xFF16181D;
    private static final int BORDER_COLOR = 0xFF3B414D;
    private static final int BUTTON_WIDTH = 12;

    public RowList(int x, int y, int width, int height)
    {
        super(Minecraft.getInstance(), width, height, y, 12);
        this.setX(x);
    }

    public void addRow(Row row)
    {
        int textWidth = this.getRowWidth() - row.getTextX() - (row.buttonIcon == null ? 2 : BUTTON_WIDTH + 2);
        row.lines = new ArrayList<>(minecraft.font.split(row.text, textWidth));
        if (row.lines.size() > row.maxLines)
        {
            row.lines = new ArrayList<>(row.lines.subList(0, row.maxLines));
            row.lines.add(FormattedCharSequence.composite(row.lines.removeLast(), FormattedCharSequence.forward("…", Style.EMPTY)));
        }
        if (row.footer != null) {row.lines.addAll(minecraft.font.split(row.footer, textWidth));}
        this.addEntry(row, Math.max(row.icon == null ? 13 : 18, row.lines.size() * 9 + 4));
    }

    public void clear()
    {
        this.clearEntries();
        this.setScrollAmount(0);
    }

    //the first one that isn't ticked yet. False if there is none
    public boolean clickFirstRow()
    {
        Row firstRow = this.children().stream().filter(row -> row.onClick != null && (row.checked == null || !row.checked.getAsBoolean())).findFirst().orElse(null);
        if (firstRow != null) {firstRow.onClick.run();}
        return firstRow != null;
    }

    //no empty space under the last row
    public void fitRows() {this.setHeight(Math.min(this.getHeight(), this.contentHeight()));}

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
        private static final int TOOLTIP_WIDTH = 170;

        private final Component text;
        @Nullable private final Runnable onClick;
        private List<FormattedCharSequence> lines = List.of();
        private int targetId = 0, maxLines = Integer.MAX_VALUE;
        @Nullable private Component tooltip, footer;
        @Nullable private ItemStack icon;
        @Nullable private BooleanSupplier checked;
        @Nullable private String buttonIcon;
        private Component buttonTooltip;
        private Runnable onButtonClick;

        //onClick : null for a title, or for something that can't be chosen
        public Row(Component text, @Nullable Runnable onClick)
        {
            this.text = text;
            this.onClick = onClick;
        }

        public Row target(int targetId) {this.targetId = targetId; return this;}
        public Row tooltip(Component tooltip) {this.tooltip = tooltip; return this;}
        public Row maxLines(int maxLines) {this.maxLines = maxLines; return this;}
        public Row footer(Component footer) {this.footer = footer; return this;} //under the text, and never cut
        public Row icon(ItemStack icon) {this.icon = icon; return this;}
        public Row checkBox(BooleanSupplier checked) {this.checked = checked; return this;}

        //at the top right of the row
        public Row button(String icon, Component tooltip, Runnable onClick)
        {
            this.buttonIcon = icon;
            this.buttonTooltip = tooltip;
            this.onButtonClick = onClick;
            return this;
        }

        private int getTextX() {return icon != null ? 21 : checked != null ? 14 : 3;}
        private boolean isOverButton(double mouseX, double mouseY) {return buttonIcon != null && mouseX >= this.getX() + this.getWidth() - BUTTON_WIDTH && mouseY < this.getY() + 13;}

        @Override public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta)
        {
            Font font = Minecraft.getInstance().font;
            boolean isButtonHovered = hovered && this.isOverButton(mouseX, mouseY);
            if (hovered)
            {
                if (onClick != null)
                {
                    graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), 0x28FFFFFF);
                    graphics.requestCursor(CursorTypes.POINTING_HAND);
                }
                Component shownTooltip = isButtonHovered ? buttonTooltip : tooltip;
                if (shownTooltip != null) {graphics.setTooltipForNextFrame(font, font.split(shownTooltip, TOOLTIP_WIDTH), this.getTooltipPositioner(), mouseX, mouseY, false);}
            }

            if (buttonIcon != null) {graphics.text(font, buttonIcon, this.getX() + this.getWidth() - BUTTON_WIDTH + 2, this.getY() + 3, isButtonHovered ? 0xFFFFE27A : 0xFF97A1B3, false);}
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

        //on the left of the list if there is enough room : under the mouse, it would hide the boxes to tick
        private ClientTooltipPositioner getTooltipPositioner()
        {
            if (this.getX() < TOOLTIP_WIDTH + 16) {return DefaultTooltipPositioner.INSTANCE;}
            return (screenWidth, screenHeight, x, y, width, height) -> new Vector2i(this.getX() - width - 12, Math.max(4, Math.min(y - 4, screenHeight - height - 4)));
        }

        @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
        {
            if (onClick == null) {return false;}
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            if (this.isOverButton(event.x(), event.y())) {onButtonClick.run();}
            else {onClick.run();}
            return true;
        }

        @Override public boolean keyPressed(KeyEvent event)
        {
            if (onClick == null || !event.isSelection()) {return false;}
            onClick.run();
            return true;
        }

        @Override public Component getNarration() {return footer == null ? text : CommonComponents.joinForNarration(text, footer);}
    }
}
