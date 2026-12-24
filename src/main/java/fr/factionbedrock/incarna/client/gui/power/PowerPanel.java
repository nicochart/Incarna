package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.tree.RowList;
import fr.factionbedrock.incarna.client.gui.tree.SidePanel;
import fr.factionbedrock.incarna.client.gui.tree.TreeCanvas;
import fr.factionbedrock.incarna.client.gui.tree.TreePanel;
import fr.factionbedrock.incarna.power.composed.*;
import fr.factionbedrock.incarna.power.composed.condition.TimeCondition;
import fr.factionbedrock.incarna.power.composed.effect.AttributeEffect;
import fr.factionbedrock.incarna.power.composed.effect.StatusEffect;
import fr.factionbedrock.incarna.power.composed.setting.*;
import fr.factionbedrock.incarna.registry.IncarnaPowerConditions;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import fr.factionbedrock.incarna.tree.Mutation;
import fr.factionbedrock.incarna.tree.TreeNode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.DyeColor;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleConsumer;

//Right part of a PowerScreen : the settings of the selected word, or what can be added there
public class PowerPanel extends SidePanel<PowerScreen>
{
    private static final int MAX_BUTTON_CHOICES = 3; //more than that are easier to read in a list

    private static boolean areInstantsShown = false; //the last ones that have been used

    @Nullable private EditBox firstField;
    @Nullable private MultiLineTextWidget infoText;
    @Nullable private PartType firstFoundPart;
    private RowList partList;

    public PowerPanel(PowerScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        Slot slot = screen.getSelection();
        PowerPart part = slot.getPart(screen.getPower());
        if (slot == Slot.NOTHING) {this.addPowerWidgets(screen.getPower());}
        else if (slot.isOutcome()) {this.addChanceWidgets(screen.getPower(), slot.line());}
        else if (part == null) {this.addPartList(slot);}
        else {this.addPartWidgets(part);}
    }

    @Nullable public EditBox getFirstField() {return firstField;}

    // ----- the whole power -----

    private void addPowerWidgets(ComposedPower power)
    {
        this.addText(PowerScreen.text("power.title").withStyle(ChatFormatting.BOLD));
        this.addText(new PowerTexts(screen.getTree(), 3).getUse(power).withStyle(ChatFormatting.GRAY));
        if (power.canRepeat())
        {
            this.addNumberField(PowerScreen.text("power.repeat"), PowerScreen.text(power.isAlways() ? "power.repeat.always.tooltip" : power.hasChances() ? "power.repeat.chances.tooltip" : "power.repeat.tooltip"),
                    ComposedPower.REPEAT, power.getRepeatDelay(), delay -> screen.changePower(other -> other.withRepeat(delay), "power.repeat"));
        }
        if (power.hasInstant())
        {
            this.addNumberField(PowerScreen.text("power.cooldown"), PowerScreen.text("power.cooldown.tooltip"), ComposedPower.COOLDOWN, power.cooldown(), delay -> screen.changePower(other -> other.withCooldown(delay), "power.cooldown"));
        }

        this.addText(PowerScreen.text("power.text"));
        int fieldHeight = Math.min(80, bottom - 24 - y);
        MultiLineEditBox field = screen.addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(y).setPlaceholder(new PowerTexts(screen.getTree(), 2).getSentence(power)).build(font, width, fieldHeight, PowerScreen.text("power.text")));
        field.setCharacterLimit(ComposedPower.TEXT.getMaxLength());
        field.setValue(power.text());
        field.setValueListener(text -> screen.changePower(other -> other.withText(text), "power.text"));
        field.setTooltip(Tooltip.create(PowerScreen.text("power.text.tooltip")));
        this.addButton(PowerScreen.text("power.delete"), bottom - 20, screen::deletePower);
    }

    // ----- chances -----

    //the other outcomes are changed from what they were when the panel was opened, whatever has been typed in between
    private void addChanceWidgets(ComposedPower power, int line)
    {
        this.addText(PowerScreen.text("power.chance").withStyle(ChatFormatting.BOLD));
        this.addNumberField(PowerScreen.text("power.chance.percent"), null, PowerOutcome.CHANCE, power.outcomes().get(line).chance(), chance -> screen.changePower(other -> other.withOutcomes(power.withChance(line, chance).outcomes()), "power.chance"));
        this.addText(PowerScreen.text(power.hasInstant() ? "power.chance.info.instant" : "power.chance.info.state").withStyle(ChatFormatting.GRAY));
        this.addText(PowerScreen.text("power.chance.info.rest").withStyle(ChatFormatting.GRAY));
        if (!power.outcomes().get(line).effects().isEmpty()) {this.addButton(PowerScreen.text("power.delete_line"), bottom - 20, screen::deleteSelection);}
    }

    // ----- what can be added -----

    private void addPartList(Slot slot)
    {
        EditBox field = screen.addRenderableWidget(new SearchField(font, x, y, width, 16, PowerScreen.text("power.search"), "", text -> this.fillPartList(slot, text)).onEnter(() -> {if (firstFoundPart != null) {screen.addPart(firstFoundPart);}}));
        this.y += 20;
        if (!slot.isEffect()) {this.addPartTabs(slot);}
        this.partList = this.addList(bottom);
        this.firstField = field;
        this.fillPartList(slot, "");
    }

    //"as long as..." (conditions) and "as soon as..." (instants)
    private void addPartTabs(Slot slot)
    {
        boolean hasInstant = slot.getInstant(screen.getPower()) != null;
        if (hasInstant) {areInstantsShown = false;}
        for (boolean isForInstants : new boolean[]{false, true})
        {
            int tabWidth = (width - 2) / 2;
            Button tab = screen.addRenderableWidget(Button.builder(PowerScreen.text(isForInstants ? "power.instants" : "power.conditions"), button ->
            {
                areInstantsShown = isForInstants;
                screen.select(slot);
            }).bounds(isForInstants ? x + width - tabWidth : x, y, tabWidth, 16).tooltip(Tooltip.create(PowerScreen.text(!isForInstants ? "power.conditions.tooltip" : hasInstant ? "power.obstacle.two_instants" : "power.instants.tooltip"))).build());
            tab.active = !isForInstants || !hasInstant;
            tab.setOverrideRenderHighlightedSprite(() -> tab.active && (tab.isHoveredOrFocused() || areInstantsShown == isForInstants));
        }
        this.y += 20;
    }

    //a search looks everywhere
    private void fillPartList(Slot slot, String search)
    {
        List<PartType> types = new ArrayList<>();
        if (slot.isEffect()) {types.addAll(IncarnaPowerEffects.EFFECT_NAMES.values());}
        if (!slot.isEffect() && (!areInstantsShown || !search.isBlank())) {types.addAll(IncarnaPowerConditions.CONDITION_NAMES.values());}
        if (!slot.isEffect() && (areInstantsShown || !search.isBlank())) {types.addAll(IncarnaPowerInstants.INSTANT_NAMES.values());}

        List<String> words = List.of(SearchField.simplify(search).split(" "));
        types.removeIf(type -> !words.stream().allMatch(PowerTexts.getSearchedWords(type)::contains));
        types.sort(Comparator.comparingInt(type -> getRank(type, words)));
        this.firstFoundPart = types.stream().filter(type -> screen.getObstacle(type) == null).findFirst().orElse(null);

        partList.clear();
        String category = "";
        for (PartType type : types)
        {
            if (search.isBlank() && !type.getCategory().equals(category))
            {
                category = type.getCategory();
                partList.addRow(new RowList.Row(PowerScreen.text("power.category." + category).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), null));
            }
            partList.addRow(this.createPartRow(type));
        }
        if (types.isEmpty()) {partList.addRow(new RowList.Row(PowerScreen.text("power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }

    //the names come before the other words
    private static int getRank(PartType type, List<String> words)
    {
        String name = SearchField.simplify(PowerTexts.getName(type).getString());
        if (name.startsWith(words.getFirst())) {return 0;}
        return words.stream().allMatch(name::contains) ? 1 : 2;
    }

    private RowList.Row createPartRow(PartType type)
    {
        Component obstacle = screen.getObstacle(type), tooltip = obstacle == null ? PowerTexts.getTooltip(type) : obstacle;
        int color = obstacle != null ? 0x667083 : type instanceof ConditionType ? 0xB9D3F5 : type instanceof InstantType ? 0xF3D19A : 0xB8E3AE;
        RowList.Row row = new RowList.Row(PowerTexts.getName(type).withColor(color), obstacle == null ? () -> screen.addPart(type) : null);
        return tooltip == null ? row : row.tooltip(tooltip);
    }

    // ----- the settings of a part -----

    private void addPartWidgets(PowerPart part)
    {
        this.addText(Component.literal(StringUtils.capitalize(PowerTexts.getName(part.type()).getString())).withStyle(ChatFormatting.BOLD));
        this.addButton(PowerScreen.text("power.delete_part"), bottom - 20, screen::deleteSelection).setTooltip(Tooltip.create(PowerScreen.text("delete.tooltip")));
        if (part.type() instanceof ConditionType) {this.addRows(List.of(new RowList.Row(PowerScreen.text("power.invert"), () -> screen.changePart(other -> other.withInverted(!other.inverted()), "")).checkBox(() -> this.getPart().inverted())));}

        for (PowerSetting<?> setting : part.type().getSettings())
        {
            if (!part.type().isUseful(setting, part, screen.getPower())) {continue;}
            switch (setting)
            {
                case RegistrySetting<?> things -> this.addThingsButton(part, things);
                case MutationSetting mutations -> this.addMutationRows(mutations);
                case ChoiceSetting choice when choice.isSingle() && choice.getOptions().size() <= MAX_BUTTON_CHOICES -> this.addChoiceButton(part, choice);
                case ChoiceSetting choice -> this.addChoiceRows(choice);
                case NumberSetting number -> this.addNumberField(PowerScreen.text("power.number." + number.getName()), null, number, part.get(number), value -> this.changeNumber(number, value));
                case TextSetting text -> this.addSettingButton(PowerScreen.text("power.command.button", part.get(text)), text);
                case ColorSetting color -> this.addColorButtons(part, color);
                default -> {}
            }
        }
        if (part.type() == IncarnaPowerEffects.SOUND) {this.addButton(PowerScreen.text("power.listen"), y, this::playSound); this.y += 24;}
        Component info = getInfo(part);
        if (info != null) {this.infoText = this.addText(info);}
    }

    private PowerPart getPart() {return screen.getSelection().getPart(screen.getPower());}

    private boolean isChosen(PowerSetting<? extends List<?>> setting, Object value) {return this.getPart().get(setting).contains(value);}

    private void addThingsButton(PowerPart part, RegistrySetting<?> setting)
    {
        Component things = part.get(setting).isEmpty() ? PowerScreen.text(setting.isRequired() ? "power.to_choose" : "power.anything") : new PowerTexts(screen.getTree(), 2).getValueText(part, setting);
        this.addSettingButton(PowerScreen.text("power.list." + setting.getName(), things.copy().withColor(part.isFilled(setting) ? 0xFFFFFF : TreeCanvas.CUT_COLOR)), setting);
    }

    private void addSettingButton(Component text, PowerSetting<?> setting)
    {
        this.addButton(text, y, () -> screen.openPicker(setting));
        this.y += 23;
    }

    private void addChoiceButton(PowerPart part, ChoiceSetting setting)
    {
        screen.addRenderableWidget(CycleButton.<String>builder(option -> PowerTexts.getOptionName(setting, option), part.get(setting).getFirst()).withValues(setting.getOptions())
                .create(x, y, width, 20, PowerScreen.text("power.choice." + setting.getName()), (button, option) -> this.choose(setting, option)));
        this.y += 23;
    }

    private void addChoiceRows(ChoiceSetting setting)
    {
        this.addRows(setting.getOptions().stream().map(option -> new RowList.Row(PowerTexts.getOptionName(setting, option), () -> this.choose(setting, option)).checkBox(() -> this.isChosen(setting, option))).toList());
    }

    //the last option of a list can't be unticked
    private void choose(ChoiceSetting setting, String option)
    {
        List<String> options = new ArrayList<>(setting.isSingle() ? List.of() : this.getPart().get(setting));
        if (!options.remove(option)) {options.add(option);}
        if (options.isEmpty()) {return;}
        screen.changePart(part -> part.with(setting, options), "");
        if (setting.isSingle()) {screen.requestRefresh();} //other settings may be needed now
    }

    private void addMutationRows(MutationSetting setting)
    {
        List<RowList.Row> rows = new ArrayList<>();
        for (TreeNode group : screen.getTree().nodes())
        {
            for (Mutation mutation : group.mutations())
            {
                rows.add(new RowList.Row(Component.literal(mutation.name()), () -> this.toggleMutation(setting, mutation.id())).checkBox(() -> this.isChosen(setting, mutation.id())));
            }
        }
        if (rows.isEmpty()) {rows.add(new RowList.Row(PowerScreen.text("power.no_mutation").withStyle(ChatFormatting.GRAY), null));}
        this.addRows(rows);
    }

    private void toggleMutation(MutationSetting setting, Integer id)
    {
        List<Integer> ids = new ArrayList<>(this.getPart().get(setting));
        ids.removeIf(other -> screen.getTree().getMutation(other) == null); //deleted since then
        if (!ids.remove(id)) {ids.add(id);}
        screen.changePart(part -> part.with(setting, ids), "");
    }

    //a list as high as its rows, if there is enough space
    private void addRows(List<RowList.Row> rows)
    {
        RowList list = this.addList(bottom - 24);
        rows.forEach(list::addRow);
        list.fitRows();
        this.y += list.getHeight() + 4;
    }

    private void addColorButtons(PowerPart part, ColorSetting setting)
    {
        int size = width / 8;
        for (DyeColor color : DyeColor.values())
        {
            int rgb = color.getTextureDiffuseColor() & 0xFFFFFF;
            screen.addRenderableWidget(new TreePanel.ColorButton(x + color.getId() % 8 * size, y + color.getId() / 8 * size, size, color, part.get(setting) == rgb, () ->
            {
                screen.changePart(other -> other.with(setting, rgb), "");
                screen.requestRefresh();
            }));
        }
        this.y += 2 * size + 4;
    }

    // ----- numbers -----

    //"0.5" and "0,5" are the same. What can't be read, or is out of the limits, becomes red and changes nothing
    private void addNumberField(Component name, @Nullable Component tooltip, NumberSetting setting, double value, DoubleConsumer onChange)
    {
        Tooltip limits = Tooltip.create(Component.empty().append(tooltip == null ? Component.empty() : tooltip.copy().append("\n")).append(PowerScreen.text("power.limits", PowerTexts.formatNumber(setting.getMin()), PowerTexts.formatNumber(setting.getMax())).withStyle(ChatFormatting.GRAY)));
        MultiLineTextWidget label = screen.addRenderableWidget(new MultiLineTextWidget(x, y + 4, name.copy().withStyle(ChatFormatting.GRAY), font).setMaxWidth(width - 46));
        label.setTooltip(limits);
        EditBox field = screen.addRenderableWidget(new EditBox(font, x + width - 42, y, 42, 16, name));
        field.setTooltip(limits);
        field.setMaxLength(10);
        field.setValue(PowerTexts.formatNumber(value));
        field.setResponder(text ->
        {
            boolean isNumber = text.matches("[+-]?[0-9]*[.,]?[0-9]*") && text.matches(".*[0-9].*");
            double number = isNumber ? Double.parseDouble(text.replace(',', '.')) : 0;
            boolean isValid = isNumber && number >= setting.getMin() && number <= setting.getMax();
            field.setTextColor(isValid ? EditBox.DEFAULT_TEXT_COLOR : TreeCanvas.CUT_COLOR);
            if (isValid) {onChange.accept(number);}
        });
        if (firstField == null) {this.firstField = field;}
        this.y += Math.max(19, label.getHeight() + 6);
    }

    private void changeNumber(NumberSetting setting, double value)
    {
        screen.changePart(part -> part.with(setting, value), "power." + setting.getName());
        if (infoText != null) {infoText.setMessage(getInfo(this.getPart()));}
    }

    //what a number really means
    @Nullable private static Component getInfo(PowerPart part)
    {
        Component text = null;
        for (PowerSetting<?> setting : part.type().getSettings())
        {
            if (setting == StatusEffect.AMPLIFIER) {text = PowerScreen.text("power.info.level", PowerTexts.getLevel(part.get(StatusEffect.AMPLIFIER).intValue()));}
            if (setting instanceof NumberSetting number && number.getName().equals("health")) {text = PowerScreen.text("power.info.hearts", PowerTexts.formatNumber(part.get(number) / 2));}
            if (setting == TimeCondition.START && TimeCondition.PERIOD.is(part, "custom")) {text = PowerScreen.text("power.info.time", PowerTexts.formatHour(TimeCondition.START.getInt(part)), PowerTexts.formatHour(TimeCondition.END.getInt(part)));}
            if (setting == AttributeEffect.ATTRIBUTE && part.isFilled(setting)) {text = PowerScreen.text("power.info.attribute", format(getAttributeValue(part, false)), format(getAttributeValue(part, true)));}
        }
        return text == null ? null : text.copy().withStyle(ChatFormatting.GRAY);
    }

    private static String format(double value) {return PowerTexts.formatNumber(Math.round(value * 10000) / 10000.0);}

    //for a player without any equipment
    public static double getAttributeValue(PowerPart part, boolean isChanged)
    {
        return AttributeEffect.ATTRIBUTE.getHolder(part, Minecraft.getInstance().getConnection().registryAccess()).map(attribute ->
        {
            AttributeInstance instance = new AttributeInstance(attribute, other -> {});
            instance.setBaseValue(Minecraft.getInstance().player.getAttributes().hasAttribute(attribute) ? Minecraft.getInstance().player.getAttributeBaseValue(attribute) : attribute.value().getDefaultValue());
            if (isChanged) {instance.addTransientModifier(AttributeEffect.createModifier(part, Incarna.id("preview")));}
            return instance.getValue();
        }).orElse(0.0);
    }

    private void playSound()
    {
        PowerPart part = this.getPart();
        if (IncarnaPowerEffects.SOUND_EVENT.getId(part) == null) {return;}
        BuiltInRegistries.SOUND_EVENT.getOptional(IncarnaPowerEffects.SOUND_EVENT.getId(part)).ifPresent(sound ->
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, IncarnaPowerEffects.PITCH.getFloat(part), Math.min(1, IncarnaPowerEffects.VOLUME.getFloat(part)))));
    }
}
