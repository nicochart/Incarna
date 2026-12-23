package fr.factionbedrock.incarna.client.gui.tree;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

//Choice of an icon among all the items of the game, including the ones added by mods
public class ItemPickerScreen extends Screen
{
    private static final int SLOT_SIZE = 18;

    private final Screen parent;
    private final Consumer<Identifier> onPick;
    private final List<SearchableItem> items = new ArrayList<>();
    private List<SearchableItem> foundItems = items;
    private String search = "";

    public ItemPickerScreen(Screen parent, Consumer<Identifier> onPick)
    {
        super(MutationTreeScreen.text("pick_icon"));
        this.parent = parent;
        this.onPick = onPick;
        for (Item item : BuiltInRegistries.ITEM)
        {
            if (item == Items.AIR) {continue;}
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            ItemStack stack = item.getDefaultInstance();
            this.items.add(new SearchableItem(id, stack, simplify(stack.getHoverName().getString())));
        }
    }

    //"Épée" is found with "epee"
    private static String simplify(String text) {return StringUtils.stripAccents(text).toLowerCase(Locale.ROOT);}

    @Override protected void init()
    {
        int columns = Math.clamp((this.width - 40) / SLOT_SIZE, 1, 18), gridWidth = columns * SLOT_SIZE + 8, x = (this.width - gridWidth) / 2;
        ItemGrid grid = this.addRenderableWidget(new ItemGrid(x, 50, columns, this.height - 84));

        EditBox searchField = this.addRenderableWidget(new EditBox(this.font, x, 24, gridWidth, 20, MutationTreeScreen.text("search")));
        String hint = searchField.getMessage().getString();
        searchField.setValue(this.search);
        searchField.setSuggestion(search.isEmpty() ? hint : null);
        searchField.setResponder(text ->
        {
            this.search = text;
            this.foundItems = this.findItems(simplify(text).strip());
            searchField.setSuggestion(text.isEmpty() ? hint : null);
            grid.setScrollAmount(0);
        });

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(this.width / 2 - 50, this.height - 26, 100, 20).build());
        this.setInitialFocus(searchField);
    }

    @Override protected void setInitialFocus() {}

    private List<SearchableItem> findItems(String text)
    {
        List<String> words = Arrays.asList(text.split(" "));
        return items.stream().filter(item -> words.stream().allMatch(item::contains)).sorted(Comparator.comparingInt(item -> item.getRank(text))).toList();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 9, 0xFFFFFFFF);
    }

    //Enter picks the first item found
    @Override public boolean keyPressed(KeyEvent event)
    {
        if (event.isConfirmation() && this.getFocused() instanceof EditBox && !foundItems.isEmpty())
        {
            this.pick(foundItems.getFirst());
            return true;
        }
        return super.keyPressed(event);
    }

    private void pick(SearchableItem item)
    {
        this.onPick.accept(item.id());
        this.onClose();
    }

    @Override public void onClose() {this.minecraft.gui.setScreen(parent);}

    private record SearchableItem(Identifier id, ItemStack stack, String name)
    {
        public boolean contains(String word) {return name.contains(word) || id.toString().contains(word);}

        //"sugar" shows the sugar before the sugar cane
        public int getRank(String text)
        {
            if (name.equals(text) || id.getPath().equals(text)) {return 0;}
            return name.startsWith(text) || id.getPath().startsWith(text) ? 1 : 2;
        }
    }

    private class ItemGrid extends AbstractScrollArea
    {
        private final int columns;

        public ItemGrid(int x, int y, int columns, int height)
        {
            super(x, y, columns * SLOT_SIZE + 8, height, ItemPickerScreen.this.title, AbstractScrollArea.defaultSettings(SLOT_SIZE));
            this.columns = columns;
        }

        @Override protected int contentHeight() {return Mth.positiveCeilDiv(foundItems.size(), columns) * SLOT_SIZE;}

        @Nullable private SearchableItem getItemAt(double mouseX, double mouseY)
        {
            int column = Mth.floor((mouseX - this.getX()) / SLOT_SIZE), row = Mth.floor((mouseY - this.getY() + this.scrollAmount()) / SLOT_SIZE);
            int index = row * columns + column;
            return this.isMouseOver(mouseX, mouseY) && column < columns && index < foundItems.size() ? foundItems.get(index) : null;
        }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            SearchableItem hoveredItem = this.getItemAt(mouseX, mouseY);
            graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
            int firstRow = (int) this.scrollAmount() / SLOT_SIZE, lastRow = firstRow + this.getHeight() / SLOT_SIZE + 1;
            for (int i = firstRow * columns; i < Math.min((lastRow + 1) * columns, foundItems.size()); i++)
            {
                SearchableItem item = foundItems.get(i);
                int x = this.getX() + i % columns * SLOT_SIZE, y = this.getY() + i / columns * SLOT_SIZE - (int) this.scrollAmount();
                graphics.fill(x, y, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, item == hoveredItem ? 0x80FFFFFF : 0x50000000);
                graphics.fakeItem(item.stack(), x, y);
            }
            graphics.disableScissor();
            this.extractScrollbar(graphics, mouseX, mouseY);

            if (hoveredItem != null)
            {
                graphics.requestCursor(CursorTypes.POINTING_HAND);
                graphics.setComponentTooltipForNextFrame(font, List.of(hoveredItem.stack().getHoverName(), Component.literal(hoveredItem.id().toString()).withStyle(ChatFormatting.DARK_GRAY)), mouseX, mouseY);
            }
        }

        @Override public void onClick(MouseButtonEvent event, boolean doubleClick)
        {
            SearchableItem item = this.getItemAt(event.x(), event.y());
            if (!this.updateScrolling(event) && item != null) {pick(item);}
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) {this.defaultButtonNarrationText(output);}
    }
}
