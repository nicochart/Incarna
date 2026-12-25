package fr.factionbedrock.incarna.client.gui.power;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.power.PowerValues.Value;
import fr.factionbedrock.incarna.power.composed.PartType;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//Choice of the things a power is about : items, biomes, sounds... or whole groups of them
public class ValuePickerScreen extends Screen
{
    private static final int CELL_WIDTH = 128, LONG_CELL_WIDTH = 210, MAX_COLUMNS = 4, CELL_HEIGHT = 18; //the sounds and the functions have long names
    private static final int SOUND_BUTTON_WIDTH = 16;

    private final Screen parent;
    private final PartType type;
    private final RegistrySetting<?> setting;
    private final Consumer<List<TagOrElementLocation>> onPick;
    private final Set<TagOrElementLocation> chosenValues;
    private final boolean hasIcons;
    private List<Value> values = List.of(), groups = List.of(), foundValues = List.of();
    private List<Identifier> knownFunctions = PowerValues.functions;
    private boolean areGroupsShown;
    private String search = "";
    private EditBox searchField;
    private ValueGrid grid;
    private Button doneButton; //only if several things can be ticked

    public ValuePickerScreen(Screen parent, PartType type, RegistrySetting<?> setting, List<TagOrElementLocation> chosenValues, Consumer<List<TagOrElementLocation>> onPick)
    {
        super(PowerScreen.text("power.picker." + setting.getName()));
        this.parent = parent;
        this.type = type;
        this.setting = setting;
        this.onPick = onPick;
        this.chosenValues = new LinkedHashSet<>(chosenValues);
        this.areGroupsShown = !chosenValues.isEmpty() && chosenValues.stream().allMatch(TagOrElementLocation::tag);
        this.loadValues();
        this.hasIcons = setting.getRegistry().equals(Registries.MOB_EFFECT) || values.stream().anyMatch(value -> !value.icon().isEmpty());
    }

    private void loadValues()
    {
        this.values = PowerValues.getValues(type, setting);
        this.groups = PowerValues.getGroups(type, setting);
        this.updateFoundValues();
    }

    // ----- widgets -----

    @Override protected void init()
    {
        int minCellWidth = setting == IncarnaPowerEffects.SOUND_EVENT || setting == IncarnaPowerEffects.FUNCTION_ID ? LONG_CELL_WIDTH : CELL_WIDTH;
        int columns = Math.clamp((this.width - 28) / minCellWidth, 1, MAX_COLUMNS), areaWidth = Math.min(this.width - 20, columns * minCellWidth * 3 / 2 + 8);
        int x = (this.width - areaWidth) / 2, tabWidth = groups.isEmpty() ? 0 : Math.max(this.font.width(PowerScreen.text("power.picker.one_by_one")), this.font.width(PowerScreen.text("power.picker.groups"))) + 10;

        this.searchField = this.addRenderableWidget(new SearchField(this.font, x, 24, areaWidth - (groups.isEmpty() ? 0 : 2 * tabWidth + 6), 20, PowerScreen.text("power.picker.search"), search, text ->
        {
            this.search = text;
            this.updateFoundValues();
            grid.setScrollAmount(0);
        }));
        if (!groups.isEmpty())
        {
            this.addTab(x + areaWidth - 2 * tabWidth - 2, tabWidth, "power.picker.one_by_one", false);
            this.addTab(x + areaWidth - tabWidth, tabWidth, "power.picker.groups", true);
        }

        this.grid = this.addRenderableWidget(new ValueGrid(x, 49, areaWidth, this.height - 49 - (setting.isSingle() ? 30 : 42), columns));
        if (setting.isSingle())
        {
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(this.width / 2 - 50, this.height - 26, 100, 20).build());
        }
        else
        {
            this.doneButton = this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.confirm()).bounds(this.width / 2 - 102, this.height - 26, 100, 20).build());
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(this.width / 2 + 2, this.height - 26, 100, 20).build());
        }
        this.setInitialFocus(searchField);
    }

    private void addTab(int x, int width, String name, boolean isForGroups)
    {
        Button tab = this.addRenderableWidget(Button.builder(PowerScreen.text(name), button ->
        {
            this.areGroupsShown = isForGroups;
            this.updateFoundValues();
            grid.setScrollAmount(0);
        }).bounds(x, 24, width, 20).build());
        tab.setOverrideRenderHighlightedSprite(() -> tab.isHoveredOrFocused() || areGroupsShown == isForGroups);
    }

    @Override protected void setInitialFocus() {}

    //the names of the functions may arrive after the screen is opened
    @Override public void tick()
    {
        if (setting != IncarnaPowerEffects.FUNCTION_ID || knownFunctions == PowerValues.functions) {return;}
        this.knownFunctions = PowerValues.functions;
        this.loadValues();
    }

    // ----- values -----

    //without any search, what is already chosen comes first. A search also finds the groups
    private void updateFoundValues()
    {
        String text = SearchField.simplify(search);
        List<Value> shownValues = areGroupsShown ? groups : values;
        if (text.isEmpty())
        {
            this.foundValues = shownValues.stream().sorted(Comparator.comparing(value -> !chosenValues.contains(value.id()))).toList();
            return;
        }
        List<String> words = Arrays.asList(text.split(" "));
        this.foundValues = (areGroupsShown ? groups.stream() : Stream.concat(groups.stream(), values.stream())).filter(value -> words.stream().allMatch(value::contains)).sorted(Comparator.comparingInt(value -> SearchField.getRank(text, value.searchedName(), value.id().id()))).toList();
    }

    private void pick(Value value)
    {
        if (setting.isSingle())
        {
            chosenValues.clear();
            chosenValues.add(value.id());
            this.confirm();
        }
        else if (!chosenValues.remove(value.id())) {chosenValues.add(value.id());}
    }

    //false as long as something must still be ticked
    private boolean canConfirm() {return !setting.isSingle() && setting.isFilled(List.copyOf(chosenValues));}

    private void confirm()
    {
        this.onPick.accept(List.copyOf(chosenValues));
        this.onClose();
    }

    @Override public void onClose() {this.minecraft.gui.setScreen(parent);}

    //whatever has been clicked, the search is ready to go on
    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        boolean isUsed = super.mouseReleased(event);
        this.setFocused(searchField);
        return isUsed;
    }

    //Enter picks the first thing found. Once more, and everything is confirmed
    @Override public boolean keyPressed(KeyEvent event)
    {
        if (!event.isConfirmation() || this.getFocused() != searchField) {return super.keyPressed(event);}
        if (search.isBlank() && this.canConfirm()) {this.confirm();}
        else if (!search.isBlank() && !foundValues.isEmpty())
        {
            this.pick(foundValues.getFirst());
            searchField.setValue("");
        }
        return true;
    }

    // ----- drawing -----

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        if (!setting.isSingle()) {doneButton.active = this.canConfirm();}
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 9, 0xFFFFFFFF);
        if (foundValues.isEmpty())
        {
            boolean hasNoFunction = values.isEmpty() && setting == IncarnaPowerEffects.FUNCTION_ID;
            graphics.textWithWordWrap(this.font, PowerScreen.text(hasNoFunction ? "power.picker.no_function" : "power.search.nothing"), grid.getX() + 6, grid.getY() + 8, grid.getWidth() - 20, 0xFFA0A0A0);
        }
        if (!setting.isSingle()) {graphics.centeredText(this.font, this.font.split(this.getChoiceText(), this.width - 20).getFirst(), this.width / 2, this.height - 38, 0xFFA0A0A0);}
    }

    private Component getChoiceText()
    {
        if (chosenValues.isEmpty()) {return PowerScreen.text(setting.isRequired() ? "power.picker.required" : "power.picker.anything");}
        String names = chosenValues.stream().map(value -> PowerValues.getName(setting.getRegistry(), value).getString()).collect(Collectors.joining(", "));
        return PowerScreen.text("power.picker.chosen", Component.literal(names).withStyle(ChatFormatting.WHITE));
    }

    private class ValueGrid extends AbstractScrollArea
    {
        private final int columns, cellWidth;

        public ValueGrid(int x, int y, int width, int height, int columns)
        {
            super(x, y, width, height, ValuePickerScreen.this.title, AbstractScrollArea.defaultSettings(CELL_HEIGHT));
            this.columns = columns;
            this.cellWidth = (width - 8) / columns;
        }

        @Override protected int contentHeight() {return Mth.positiveCeilDiv(foundValues.size(), columns) * CELL_HEIGHT;}

        @Nullable private Value getValueAt(double mouseX, double mouseY)
        {
            int column = Mth.floor((mouseX - this.getX()) / cellWidth), row = Mth.floor((mouseY - this.getY() + this.scrollAmount()) / CELL_HEIGHT);
            int index = row * columns + column;
            return this.isMouseOver(mouseX, mouseY) && column < columns && index < foundValues.size() ? foundValues.get(index) : null;
        }

        private boolean isOverSoundButton(double mouseX) {return setting.getRegistry().equals(Registries.SOUND_EVENT) && (mouseX - this.getX()) % cellWidth >= cellWidth - SOUND_BUTTON_WIDTH - 1;}

        @Override public void onClick(MouseButtonEvent event, boolean doubleClick)
        {
            Value value = this.getValueAt(event.x(), event.y());
            if (this.updateScrolling(event) || value == null) {return;}
            SoundManager sounds = minecraft.getSoundManager();
            if (this.isOverSoundButton(event.x()))
            {
                sounds.stop();
                sounds.play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.getValue(value.id().id()), 1.0F, 1.0F));
                return;
            }
            playButtonClickSound(sounds);
            pick(value);
        }

        @Override public void playDownSound(SoundManager soundManager) {}

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            Value hoveredValue = this.getValueAt(mouseX, mouseY);
            graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
            int firstRow = (int) this.scrollAmount() / CELL_HEIGHT, lastRow = firstRow + this.getHeight() / CELL_HEIGHT + 1;
            for (int i = firstRow * columns; i < Math.min((lastRow + 1) * columns, foundValues.size()); i++)
            {
                this.drawValue(graphics, foundValues.get(i), this.getX() + i % columns * cellWidth, this.getY() + i / columns * CELL_HEIGHT - (int) this.scrollAmount(), foundValues.get(i) == hoveredValue, mouseX);
            }
            graphics.disableScissor();
            this.extractScrollbar(graphics, mouseX, mouseY);
            if (hoveredValue == null) {return;}
            graphics.requestCursor(CursorTypes.POINTING_HAND);
            graphics.setTooltipForNextFrame(this.getTooltip(hoveredValue).stream().flatMap(line -> font.split(line, 200).stream()).toList(), mouseX, mouseY);
        }

        private void drawValue(GuiGraphicsExtractor graphics, Value value, int x, int y, boolean isHovered, int mouseX)
        {
            boolean isChosen = chosenValues.contains(value.id()), hasSound = setting.getRegistry().equals(Registries.SOUND_EVENT);
            int right = x + cellWidth - 2, textX = x + 4;
            graphics.fill(x, y, right, y + CELL_HEIGHT - 1, isHovered ? 0x60FFFFFF : isChosen ? 0x803A7A3F : 0x70000000);
            if (!setting.isSingle())
            {
                graphics.outline(x + 4, y + 4, 9, 9, isChosen ? 0xFF7FD36B : 0xFF97A1B3);
                if (isChosen) {graphics.fill(x + 6, y + 6, x + 11, y + 11, 0xFF7FD36B);}
                textX += 13;
            }
            if (hasIcons)
            {
                if (setting.getRegistry().equals(Registries.MOB_EFFECT)) {BuiltInRegistries.MOB_EFFECT.get(value.id().id()).ifPresent(effect -> graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect), x + (setting.isSingle() ? 2 : 15), y, 16, 16));}
                else {graphics.fakeItem(value.icon(), textX - 2, y);}
                textX += 17;
            }
            if (hasSound)
            {
                boolean isButtonHovered = isHovered && this.isOverSoundButton(mouseX);
                graphics.text(font, "▶", right - SOUND_BUTTON_WIDTH + 5, y + 5, isButtonHovered ? 0xFFFFE27A : 0xFFB4BCCB, false);
            }

            Component name = value.id().tag() ? value.name().copy().append(" (" + value.content().size() + ")") : value.name();
            graphics.enableScissor(textX, y, right - (hasSound ? SOUND_BUTTON_WIDTH : 2), y + CELL_HEIGHT);
            graphics.text(font, name, textX, y + 5, value.id().tag() ? 0xFFF3D19A : 0xFFFFFFFF, false);
            graphics.disableScissor();
        }

        //the id, and what is in a group
        private List<Component> getTooltip(Value value)
        {
            List<Component> lines = new ArrayList<>();
            lines.add(value.name());
            if (value.id().tag())
            {
                String names = value.content().stream().limit(12).map(id -> PowerValues.getName(setting.getRegistry(), new TagOrElementLocation(id, false)).getString()).collect(Collectors.joining(", "));
                lines.add(Component.literal(names + (value.content().size() > 12 ? "…" : "")).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.literal(value.id().toString()).withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) {this.defaultButtonNarrationText(output);}
    }
}
