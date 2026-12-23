package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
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
import java.util.function.Consumer;

//Right part of the editor : the settings of the selected box, mutation or path
public class TreePanel
{
    private static final int MAX_NAME_LENGTH = 32;

    private final MutationTreeScreen screen;
    private final Font font;
    private final int x, width, bottom;
    private int y;
    @Nullable private EditBox nameField;
    @Nullable private RowList list;

    public TreePanel(MutationTreeScreen screen, int x, int y, int width, int bottom)
    {
        this.screen = screen;
        this.font = screen.getFont();
        this.x = x;
        this.y = y;
        this.width = width;
        this.bottom = bottom;
        this.addWidgets(screen.getTree(), screen.getSelectedId());
    }

    @Nullable public EditBox getNameField() {return nameField;}
    public int getHoveredTargetId() {return list == null ? 0 : list.getHoveredTargetId();}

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

        this.addText(MutationTreeScreen.text("powers"));
        this.addDeleteButton();
        RowList list = this.addList(bottom - 24);
        for (String power : IncarnaPowers.POWER_NAMES.keySet())
        {
            list.addRow(new RowList.Row(getPowerName(power), () -> this.togglePower(mutation.id(), power))
                    .checkBox(() -> screen.getMutation(mutation.id()) != null && screen.getMutation(mutation.id()).powers().contains(power))
                    .tooltip(getPowerDescription(power)));
        }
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
        screen.changeMutation(mutationId, mutation ->
        {
            List<String> powers = new ArrayList<>(mutation.powers());
            if (!powers.remove(power)) {powers.add(power);}
            return mutation.withPowers(List.copyOf(powers));
        }, "");
    }

    private void addText(Component text)
    {
        MultiLineTextWidget widget = screen.addRenderableWidget(new MultiLineTextWidget(x, y, text, font).setMaxWidth(width));
        this.y += widget.getHeight() + 5;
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

    private RowList addList(int listBottom)
    {
        this.list = screen.addRenderableWidget(new RowList(x, y, width, Math.max(20, listBottom - y)));
        return list;
    }

    private void addDeleteButton()
    {
        screen.addRenderableWidget(Button.builder(MutationTreeScreen.text("delete"), button -> screen.deleteSelection()).bounds(x, bottom - 20, width, 20).tooltip(Tooltip.create(MutationTreeScreen.text("delete.tooltip"))).build());
    }

    //lighter than the color itself : some of them would be hard to read
    private static int getTextColor(DyeColor color) {return ARGB.srgbLerp(0.35F, color.getTextureDiffuseColor(), 0xFFFFFFFF);}

    public static MutableComponent getPowerName(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power);}
    public static MutableComponent getPowerDescription(String power) {return Component.translatable("power."+Incarna.MOD_ID+"."+power+".desc");}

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

    private static class ColorButton extends Button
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
