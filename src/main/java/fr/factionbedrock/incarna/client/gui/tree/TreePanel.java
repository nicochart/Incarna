package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.LevelGauges;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.IntStream;

//Right part of the editor : the settings of the selected box or path
public class TreePanel extends SidePanel<MutationTreeScreen>
{
    @Nullable private EditBox nameField, searchField;
    @Nullable private MultiLineTextWidget levelsText;
    @Nullable private CycleButton<Integer> rankButton;
    private RowList mutationList;
    private int groupId = 0; //0 if no group is selected

    public TreePanel(MutationTreeScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        this.addWidgets(screen.getTree(), screen.getSelectedId());
    }

    @Nullable public EditBox getNameField() {return nameField;}
    @Nullable public EditBox getSearchField() {return searchField;}

    //the list stays where it was when the screen is refreshed, on the way back from a mutation for example
    public void keepPlaceOf(TreePanel previousPanel)
    {
        if (groupId == 0 || groupId != previousPanel.groupId) {return;}
        searchField.setValue(previousPanel.searchField.getValue());
        mutationList.setScrollAmount(previousPanel.mutationList.scrollAmount());
    }

    private void addWidgets(MutationTree tree, int selectedId)
    {
        TreeNode node = tree.getNode(selectedId);
        TreePath path = tree.getPath(selectedId);
        if (path != null) {this.addPathWidgets(tree, path);}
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

        int starts = tree.getStarts().size();
        this.addText(MutationTreeScreen.text("content", starts, tree.nodes().size() - starts, tree.mutations().size(), tree.paths().size()).withStyle(ChatFormatting.GRAY));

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
            Runnable onClick = tree.getMutation(warning.targetId()) == null ? () -> screen.show(warning.targetId()) : () -> screen.openMutation(warning.targetId());
            RowList.Row row = new RowList.Row(Component.literal("⚠ ").withStyle(ChatFormatting.YELLOW).append(warning.text().copy().withStyle(ChatFormatting.WHITE)), onClick).target(warning.targetId());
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
        this.nameField = this.addNameAndIcon(start.name(), start.icon(),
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
        this.groupId = group.id();
        this.addText(MutationTreeScreen.text("group").withStyle(ChatFormatting.BOLD));
        this.nameField = this.addNameAndIcon(group.name(), group.icon(),
                name -> screen.changeNode(group.id(), node -> node.withName(name), "name"),
                icon -> screen.changeNode(group.id(), node -> node.withIcon(icon), ""));

        MutableComponent starts = Component.empty();
        for (TreeNode start : screen.getChecker().getStartsLeadingTo(group))
        {
            starts.append(starts.getSiblings().isEmpty() ? "" : ", ").append(Component.literal(start.name()).withColor(getTextColor(start.color())));
        }
        this.addText(starts.getSiblings().isEmpty() ? MutationTreeScreen.text("available_from.nowhere").withStyle(ChatFormatting.RED) : MutationTreeScreen.text("available_from", starts).withStyle(ChatFormatting.GRAY));

        this.rankButton = screen.addRenderableWidget(CycleButton.<Integer>builder(ranks -> Component.literal("" + ranks), group.ranks()).withValues(IntStream.rangeClosed(1, TreeNode.MAX_RANKS).boxed().toList())
                .create(x, y, width, 20, MutationTreeScreen.text("ranks"), (button, ranks) -> screen.changeNode(group.id(), node -> node.withRanks(ranks), "")));
        this.updateRankButton();
        this.y += 24;

        Component createText = MutationTreeScreen.text("mutation.add");
        int buttonWidth = font.width(createText) + 10;
        this.searchField = screen.addRenderableWidget(new SearchField(font, x, y, width - buttonWidth - 2, 16, MutationTreeScreen.text("power.search"), "", this::fillMutationList).onEnter(this::tickFirstMutation));
        screen.addRenderableWidget(Button.builder(createText, button -> {searchField.setValue(""); screen.openMutation(0);}).bounds(x + width - buttonWidth, y, buttonWidth, 16).tooltip(Tooltip.create(MutationTreeScreen.text("mutation.add.tooltip"))).build());
        this.y += 20;
        this.addDeleteButton();
        this.mutationList = this.addList(bottom - 24);
        this.fillMutationList("");
    }

    //the ticked ones first, then the other ones, beginning with the last one
    private void fillMutationList(String search)
    {
        MutationTree tree = screen.getTree();
        mutationList.clear();
        for (boolean isTicked : new boolean[]{true, false})
        {
            for (Mutation mutation : tree.mutations().reversed())
            {
                if (tree.getNode(groupId).mutations().contains(mutation.id()) == isTicked && SearchField.matches(search, () -> PowerTexts.getSearchedText(tree, mutation))) {mutationList.addRow(this.createRow(mutation));}
            }
        }
        if (mutationList.children().isEmpty()) {mutationList.addRow(new RowList.Row(MutationTreeScreen.text(tree.mutations().isEmpty() ? "mutations.empty" : "power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }

    private RowList.Row createRow(Mutation mutation)
    {
        MutableComponent description = new PowerTexts(screen.getTree(), 2).getDescription(mutation).withStyle(ChatFormatting.GRAY);
        return new RowList.Row(Component.literal(mutation.name()), () -> this.toggleMutation(mutation.id())).icon(TreeCanvas.getIcon(mutation.icon()), TreeCanvas.getColor(mutation)).target(mutation.id())
                .checkBox(() -> screen.getTree().getNode(groupId) != null && screen.getTree().getNode(groupId).mutations().contains(mutation.id()))
                .maxLines(2).footer(description).maxFooterLines(1).tooltip(description)
                .button("✎", MutationTreeScreen.text("mutation.edit"), () -> screen.openMutation(mutation.id()));
    }

    private void toggleMutation(int mutationId)
    {
        screen.changeNode(groupId, group -> group.withMutations(toggle(group.mutations(), mutationId)), "");
        this.updateRankButton();
    }

    private void tickFirstMutation()
    {
        if (mutationList.clickFirstRow()) {searchField.setValue("");}
    }

    //ranks are only for the powers that can get stronger
    private void updateRankButton()
    {
        rankButton.active = screen.getTree().canHaveRanks(screen.getTree().getNode(groupId));
        rankButton.setTooltip(Tooltip.create(MutationTreeScreen.text(rankButton.active ? "ranks.tooltip" : "ranks.useless")));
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

    private void addDeleteButton()
    {
        screen.addRenderableWidget(Button.builder(MutationTreeScreen.text("delete"), button -> screen.deleteSelection()).bounds(x, bottom - 20, width, 20).tooltip(Tooltip.create(MutationTreeScreen.text("delete.tooltip"))).build());
    }

    //lighter than the color itself : some of them would be hard to read
    private static int getTextColor(DyeColor color) {return ARGB.srgbLerp(0.35F, color.getTextureDiffuseColor(), 0xFFFFFFFF);}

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
