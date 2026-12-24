package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.LevelGauges;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.IntStream;

//Right part of the editor : the settings of the selected box, mutation or path
public class TreePanel extends SidePanel<MutationTreeScreen>
{
    private static final int MAX_NAME_LENGTH = 32;

    @Nullable private EditBox nameField, searchField;
    @Nullable private MultiLineTextWidget levelsText;
    @Nullable private CycleButton<Integer> rankButton;
    private RowList powerList;

    public TreePanel(MutationTreeScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        this.addWidgets(screen.getTree(), screen.getSelectedId());
    }

    @Nullable public EditBox getNameField() {return nameField;}
    @Nullable public EditBox getSearchField() {return searchField;}

    private void addWidgets(MutationTree tree, int selectedId)
    {
        TreeNode node = tree.getNode(selectedId), group = tree.getGroupOf(selectedId);
        TreePath path = tree.getPath(selectedId);
        if (path != null) {this.addPathWidgets(tree, path);}
        else if (group != null) {this.addMutationWidgets(group, group.getMutation(selectedId));}
        else if (node == null) {this.addTreeWidgets(tree);}
        else if (node.isStart()) {this.addStartWidgets(node);}
        else {this.addGroupWidgets(node);}
    }

    //nothing is selected
    private void addTreeWidgets(MutationTree tree)
    {
        this.addText(MutationTreeScreen.text("title").withStyle(ChatFormatting.BOLD));
        if (tree.nodes().isEmpty())
        {
            this.addText(MutationTreeScreen.text("empty").withStyle(ChatFormatting.GRAY));
            return;
        }

        int starts = tree.getStarts().size(), mutations = tree.nodes().stream().mapToInt(node -> node.mutations().size()).sum();
        this.addText(MutationTreeScreen.text("content", starts, tree.nodes().size() - starts, mutations, tree.paths().size()).withStyle(ChatFormatting.GRAY));

        this.addText(MutationTreeScreen.text("levels"));
        this.addNumberField("levels.max", tree.levels().maxLevel(), 1, LevelSettings.MAX_LEVEL, LevelSettings::withMaxLevel);
        this.addNumberField("levels.first", tree.levels().firstLevel(), 1, LevelSettings.MAX_MINUTES, LevelSettings::withFirstLevel);
        this.addNumberField("levels.increase", tree.levels().increase(), 0, LevelSettings.MAX_MINUTES, LevelSettings::withIncrease);
        this.levelsText = this.addText(getLevelsText(tree.levels()));

        List<TreeChecker.Warning> warnings = screen.getChecker().getWarnings();
        this.addText(MutationTreeScreen.text("checks"));
        if (warnings.isEmpty())
        {
            this.addText(MutationTreeScreen.text("checks.ok").withStyle(ChatFormatting.GREEN));
            return;
        }
        RowList list = this.addList(bottom);
        for (TreeChecker.Warning warning : warnings)
        {
            RowList.Row row = new RowList.Row(Component.literal("⚠ ").withStyle(ChatFormatting.YELLOW).append(warning.text().copy().withStyle(ChatFormatting.WHITE)), () -> screen.show(warning.targetId())).target(warning.targetId());
            if (tree.getPath(warning.targetId()) != null) {row.tooltip(MutationTreeScreen.text("warning.detour.tooltip"));}
            list.addRow(row);
        }
    }

    private void addNumberField(String name, int value, int min, int max, BiFunction<LevelSettings, Integer, LevelSettings> change)
    {
        Tooltip tooltip = Tooltip.create(MutationTreeScreen.text(name + ".tooltip", min, max));
        MultiLineTextWidget label = screen.addRenderableWidget(new MultiLineTextWidget(x, y + 4, MutationTreeScreen.text(name).withStyle(ChatFormatting.GRAY), font));
        label.setTooltip(tooltip);
        EditBox field = screen.addRenderableWidget(new EditBox(font, x + width - 32, y, 32, 16, MutationTreeScreen.text(name)));
        field.setTooltip(tooltip);
        field.setMaxLength(3);
        field.setValue(String.valueOf(value));
        field.setResponder(text ->
        {
            int number = text.matches("[0-9]+") ? Integer.parseInt(text) : -1;
            boolean isValid = number >= min && number <= max;
            field.setTextColor(isValid ? EditBox.DEFAULT_TEXT_COLOR : TreeCanvas.CUT_COLOR);
            if (!isValid) {return;}
            screen.changeLevels(levels -> change.apply(levels, number), name);
            levelsText.setMessage(getLevelsText(screen.getTree().levels()));
        });
        this.y += 18;
    }

    private static Component getLevelsText(LevelSettings levels)
    {
        return MutationTreeScreen.text("levels.duration", levels.maxLevel(), LevelGauges.getDuration(levels.getTimeBetween(1, levels.maxLevel()))).withStyle(ChatFormatting.GRAY);
    }

    private void addStartWidgets(TreeNode start)
    {
        this.addText(MutationTreeScreen.text("start").withStyle(ChatFormatting.BOLD));
        this.addNameAndIcon(start.name(), start.icon(),
                name -> screen.changeNode(start.id(), node -> node.withName(name), "name"),
                icon -> screen.changeNode(start.id(), node -> node.withIcon(icon), ""));

        this.addText(MutationTreeScreen.text("color"));
        int size = width / 8;
        for (DyeColor color : DyeColor.values())
        {
            if (color == DyeColor.BLACK) {continue;} //can't be seen on the dark background
            ColorButton button = new ColorButton(x + color.getId() % 8 * size, y + color.getId() / 8 * size, size, color, start.color() == color, () -> {screen.changeNode(start.id(), node -> node.withColor(color), ""); screen.requestRefresh();});
            screen.addRenderableWidget(button);
        }
        this.addDeleteButton();
    }

    private void addGroupWidgets(TreeNode group)
    {
        this.addText(MutationTreeScreen.text("group").withStyle(ChatFormatting.BOLD));
        this.addNameAndIcon(group.name(), group.icon(),
                name -> screen.changeNode(group.id(), node -> node.withName(name), "name"),
                icon -> screen.changeNode(group.id(), node -> node.withIcon(icon), ""));

        screen.addRenderableWidget(CycleButton.booleanBuilder(MutationTreeScreen.text("choice.single"), MutationTreeScreen.text("choice.several"), group.singleChoice())
                .withTooltip(value -> Tooltip.create(MutationTreeScreen.text(value ? "choice.single.tooltip" : "choice.several.tooltip")))
                .create(x, y, width, 20, MutationTreeScreen.text("choice"), (button, value) -> screen.changeNode(group.id(), node -> node.withSingleChoice(value), "")));
        this.y += 24;

        MutableComponent starts = Component.empty();
        for (TreeNode start : screen.getChecker().getStartsLeadingTo(group))
        {
            starts.append(starts.getSiblings().isEmpty() ? "" : ", ").append(Component.literal(start.name()).withColor(getTextColor(start.color())));
        }
        this.addText(starts.getSiblings().isEmpty() ? MutationTreeScreen.text("available_from.nowhere").withStyle(ChatFormatting.RED) : MutationTreeScreen.text("available_from", starts).withStyle(ChatFormatting.GRAY));

        this.addDeleteButton();
        RowList list = this.addList(bottom - 48);
        for (Mutation mutation : group.mutations())
        {
            list.addRow(new RowList.Row(Component.literal(mutation.name()), () -> screen.select(mutation.id())).icon(TreeCanvas.getIcon(mutation.icon())).target(mutation.id()));
        }
        screen.addRenderableWidget(Button.builder(MutationTreeScreen.text("add_mutation"), button -> screen.addMutation(group.id())).bounds(x, bottom - 44, width, 20).build());
    }

    private void addMutationWidgets(TreeNode group, Mutation mutation)
    {
        screen.addRenderableWidget(Button.builder(Component.literal("← " + group.name()), button -> screen.select(group.id())).bounds(x, y, width, 16).build());
        this.y += 20;
        this.addText(MutationTreeScreen.text("mutation").withStyle(ChatFormatting.BOLD));
        this.addNameAndIcon(mutation.name(), mutation.icon(),
                name -> screen.changeMutation(mutation.id(), other -> other.withName(name), "name"),
                icon -> screen.changeMutation(mutation.id(), other -> other.withIcon(icon), ""));

        this.rankButton = screen.addRenderableWidget(CycleButton.<Integer>builder(ranks -> Component.literal("" + ranks), mutation.ranks()).withValues(IntStream.rangeClosed(1, Mutation.MAX_RANKS).boxed().toList())
                .create(x, y, width, 20, MutationTreeScreen.text("ranks"), (button, ranks) -> screen.changeMutation(mutation.id(), other -> other.withRanks(ranks), "")));
        this.updateRankButton(mutation);
        this.y += 24;

        Component composeText = MutationTreeScreen.text("power.add");
        int buttonWidth = font.width(composeText) + 10;
        this.searchField = screen.addRenderableWidget(new SearchField(font, x, y, width - buttonWidth - 2, 16, MutationTreeScreen.text("power.search"), "", search -> this.fillPowerList(mutation.id(), search)).onEnter(this::tickFirstPower));
        screen.addRenderableWidget(Button.builder(composeText, button -> screen.composePower(0)).bounds(x + width - buttonWidth, y, buttonWidth, 16).tooltip(Tooltip.create(MutationTreeScreen.text("power.add.tooltip"))).build());
        this.y += 20;
        this.addDeleteButton();
        this.powerList = this.addList(bottom - 24);
        this.fillPowerList(mutation.id(), "");
    }

    //the ticked ones first, then the composed ones, beginning with the last one
    private void fillPowerList(int mutationId, String search)
    {
        MutationTree tree = screen.getTree();
        Mutation mutation = tree.getMutation(mutationId);
        powerList.clear();
        for (boolean isTicked : new boolean[]{true, false})
        {
            for (ComposedPower power : tree.composedPowers().reversed())
            {
                if (mutation.composedPowers().contains(power.id()) == isTicked && SearchField.matches(search, PowerTexts.getSearchedText(tree, power))) {this.addComposedPowerRow(mutationId, power);}
            }
            for (String power : IncarnaPowers.POWER_NAMES.keySet())
            {
                if (mutation.powers().contains(power) == isTicked && SearchField.matches(search, getPowerName(power).getString() + " " + getPowerDescription(power).getString())) {this.addPowerRow(mutationId, power);}
            }
        }
        if (powerList.children().isEmpty()) {powerList.addRow(new RowList.Row(MutationTreeScreen.text("power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }

    private void tickFirstPower()
    {
        if (powerList.clickFirstRow()) {searchField.setValue("");}
    }

    private void addPowerRow(int mutationId, String power)
    {
        powerList.addRow(new RowList.Row(getPowerName(power), () -> this.togglePower(mutationId, power))
                .checkBox(() -> screen.getTree().getMutation(mutationId) != null && screen.getTree().getMutation(mutationId).powers().contains(power))
                .tooltip(IncarnaPowers.hasRanks(power) ? getPowerDescription(power).append(". ").append(MutationTreeScreen.text("ranks.power")) : getPowerDescription(power)));
    }

    private void addComposedPowerRow(int mutationId, ComposedPower power)
    {
        PowerTexts texts = new PowerTexts(screen.getTree(), 2);
        powerList.addRow(new RowList.Row(texts.getTitle(power), () -> this.toggleComposedPower(mutationId, power.id())).maxLines(3).tooltip(texts.getSentence(power))
                .checkBox(() -> screen.getTree().getMutation(mutationId) != null && screen.getTree().getMutation(mutationId).composedPowers().contains(power.id()))
                .button("✎", MutationTreeScreen.text("power.edit"), () -> screen.composePower(power.id())));
    }

    //ranks are only for the powers that can get stronger
    private void updateRankButton(Mutation mutation)
    {
        rankButton.active = mutation.canHaveRanks();
        rankButton.setTooltip(Tooltip.create(MutationTreeScreen.text(mutation.canHaveRanks() ? "ranks.tooltip" : "ranks.useless")));
    }

    private void addPathWidgets(MutationTree tree, TreePath path)
    {
        this.addText(MutationTreeScreen.text("path").withStyle(ChatFormatting.BOLD));
        this.addText(screen.getPathName(path).withStyle(ChatFormatting.GRAY));
        this.addText(MutationTreeScreen.text("path.cuts"));

        this.addDeleteButton();
        RowList list = this.addList(bottom - 48);
        for (TreePath other : tree.paths())
        {
            boolean isNextTo = other.links(path.from()) || other.links(path.to());
            if (other == path || !isNextTo && !tree.areCut(path.id(), other.id())) {continue;}
            list.addRow(new RowList.Row(screen.getPathName(other), () -> screen.toggleCut(path.id(), other.id())).checkBox(() -> screen.getTree().areCut(path.id(), other.id())).target(other.id()));
        }
        Button cutButton = Button.builder(Component.empty().append(TreeCanvas.SCISSORS).append(" ").append(MutationTreeScreen.text("path.cut_on_tree")), button -> screen.toggleTool(MutationTreeScreen.Tool.CUT_PATHS)).bounds(x, bottom - 44, width, 20).tooltip(Tooltip.create(MutationTreeScreen.text("path.cut_on_tree.tooltip"))).build();
        cutButton.setOverrideRenderHighlightedSprite(() -> cutButton.isHoveredOrFocused() || screen.getTool() == MutationTreeScreen.Tool.CUT_PATHS);
        screen.addRenderableWidget(cutButton);
    }

    private void togglePower(int mutationId, String power)
    {
        screen.changeMutation(mutationId, mutation -> mutation.withPowers(toggle(mutation.powers(), power)), "");
        this.updateRankButton(screen.getTree().getMutation(mutationId));
    }

    private void toggleComposedPower(int mutationId, int powerId)
    {
        screen.changeMutation(mutationId, mutation -> mutation.withComposedPowers(toggle(mutation.composedPowers(), powerId)), "");
    }

    private static <T> List<T> toggle(List<T> list, T element)
    {
        List<T> newList = new ArrayList<>(list);
        if (!newList.remove(element)) {newList.add(element);}
        return List.copyOf(newList);
    }

    private void addNameAndIcon(String name, Identifier icon, Consumer<String> onRename, Consumer<Identifier> onIconChange)
    {
        screen.addRenderableWidget(new IconButton(x, y, TreeCanvas.getIcon(icon), () -> screen.pickIcon(onIconChange)));
        this.nameField = screen.addRenderableWidget(new EditBox(font, x + 22, y, width - 22, 20, MutationTreeScreen.text("name")));
        nameField.setMaxLength(MAX_NAME_LENGTH);
        nameField.setValue(name);
        nameField.setResponder(text -> {if (!text.isBlank()) {onRename.accept(text);}}); //a name is never empty
        this.y += 25;
    }

    private void addDeleteButton()
    {
        screen.addRenderableWidget(Button.builder(MutationTreeScreen.text("delete"), button -> screen.deleteSelection()).bounds(x, bottom - 20, width, 20).tooltip(Tooltip.create(MutationTreeScreen.text("delete.tooltip"))).build());
    }

    //lighter than the color itself : some of them would be hard to read
    private static int getTextColor(DyeColor color) {return ARGB.srgbLerp(0.35F, color.getTextureDiffuseColor(), 0xFFFFFFFF);}

    private static class IconButton extends Button
    {
        private final ItemStack icon;

        public IconButton(int x, int y, ItemStack icon, Runnable onPress)
        {
            super(x, y, 20, 20, MutationTreeScreen.text("pick_icon"), button -> onPress.run(), DEFAULT_NARRATION);
            this.icon = icon;
            this.setTooltip(Tooltip.create(this.getMessage()));
        }

        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            this.extractDefaultSprite(graphics);
            graphics.fakeItem(icon, this.getX() + 2, this.getY() + 2);
        }
    }

    public static class ColorButton extends Button
    {
        private final DyeColor color;
        private final boolean selected;

        public ColorButton(int x, int y, int size, DyeColor color, boolean selected, Runnable onPress)
        {
            super(x, y, size, size, Component.translatable("color.minecraft." + color.getName()), button -> onPress.run(), DEFAULT_NARRATION);
            this.color = color;
            this.selected = selected;
            this.setTooltip(Tooltip.create(this.getMessage()));
        }

        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            if (selected || this.isHoveredOrFocused()) {graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), selected ? 0xFFFFFFFF : 0xFF97A1B3);}
            graphics.fill(this.getX() + 2, this.getY() + 2, this.getRight() - 2, this.getBottom() - 2, color.getTextureDiffuseColor());
        }
    }
}
