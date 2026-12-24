package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.LevelGauges;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

//Right part of the screen of the players : their level, or what they have selected and what it would cost
public class PlayerTreePanel extends SidePanel<PlayerTreeScreen>
{
    private static final int CUT_BUTTON_COLOR = 0xFFFF9A93;

    private final MutationTree tree;
    private final PlayerChoices choices;
    private final PlayerProgress progress;
    @Nullable private Button takeButton;

    public PlayerTreePanel(PlayerTreeScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        this.choices = screen.getChoices();
        this.tree = choices.getTree();
        this.progress = choices.getProgress();

        TreeNode node = tree.getNodeWith(screen.getSelectedId());
        if (node == null) {this.addProgressWidgets();}
        else if (node.isStart() || node.id() != screen.getSelectedId()) {this.addChoiceWidgets(node, node.getMutation(screen.getSelectedId()));}
        else {this.addGroupWidgets(node);}
    }

    @Nullable public Button getTakeButton() {return takeButton;}

    //nothing is selected
    private void addProgressWidgets()
    {
        if (tree.getStarts().isEmpty()) {return;}
        if (screen.canCheat())
        {
            Button levelButton = this.addButton(PlayerTreeScreen.text("player.gain_level"), bottom - 42, screen::gainLevel);
            levelButton.active = progress.getLevel() < tree.levels().maxLevel();
            this.addButton(PlayerTreeScreen.text("player.restart"), bottom - 20, screen::restart);
        }
        int listBottom = screen.canCheat() ? bottom - 46 : bottom;

        if (progress.carriesNothing())
        {
            this.addText(PlayerTreeScreen.text("player.choose_start.title").withStyle(ChatFormatting.BOLD));
            this.addText(PlayerTreeScreen.text("player.choose_start.info").withStyle(ChatFormatting.GRAY));
            RowList list = this.addList(listBottom);
            tree.getStarts().forEach(start -> this.addRow(list, start.id(), Component.literal(start.name()), start.icon()));
            return;
        }

        this.addText(PlayerTreeScreen.text("player.level", progress.getLevel()).withStyle(ChatFormatting.BOLD));
        this.addText(PlayerTreeScreen.text("player.points", progress.points()).withColor(progress.points() > 0 ? PlayerTreeCanvas.POINTS_COLOR : TreeCanvas.DISABLED_COLOR));
        LevelGauges gauges = screen.addRenderableOnly(new LevelGauges(x, y, width, true));
        this.y += gauges.getHeight() + 6;
        this.addText(PlayerTreeScreen.text("player.mutations"));
        RowList list = this.addList(listBottom);
        for (TreeNode node : tree.nodes())
        {
            if (node.id() == progress.start()) {this.addRow(list, node.id(), Component.literal(node.name()), node.icon());}
            node.mutations().stream().filter(mutation -> progress.getRank(mutation.id()) > 0).forEach(mutation -> this.addRow(list, mutation.id(), Component.literal(this.getName(mutation)), mutation.icon()));
        }
    }

    private void addGroupWidgets(TreeNode group)
    {
        this.addTitle(group.name(), group.icon());
        if (group.singleChoice()) {this.addText(PlayerTreeScreen.text("single_choice").withStyle(ChatFormatting.GRAY));}
        int listHeight = Math.min(group.mutations().size() * 18 + 4, (bottom - y) / 2);
        RowList list = this.addList(y + listHeight);
        group.mutations().forEach(mutation -> this.addRow(list, mutation.id(), Component.literal(this.getName(mutation)).withColor(this.getColor(mutation)), mutation.icon()));
        this.y += listHeight + 4;

        MutableComponent text = Component.empty().append(screen.getState(group));
        this.addConsequences(text, screen.getCrossing());
        this.addScrollableText(text, bottom);
    }

    //mutation : null for a starting point
    private void addChoiceWidgets(TreeNode node, @Nullable Mutation mutation)
    {
        if (mutation != null && node.mutations().size() > 1)
        {
            screen.addRenderableWidget(Button.builder(Component.literal("← " + node.name()), button -> screen.select(node.id())).bounds(x, y, width, 16).build());
            this.y += 20;
        }
        this.addTitle(mutation == null ? node.name() : this.getName(mutation), mutation == null ? node.icon() : mutation.icon());
        if (mutation != null && node.mutations().size() == 1) {this.addText(Component.literal(node.name()).withStyle(ChatFormatting.GRAY));}

        int id = mutation == null ? node.id() : mutation.id();
        String obstacle = choices.getObstacle(id);
        PlayerChoices.Crossing crossing = screen.getCrossing();
        MutableComponent text = mutation == null ? this.getDescription(node) : this.getDescription(mutation);
        if (obstacle != null) {addParagraph(text, screen.getObstacleText(node, id, obstacle));}
        boolean canBeTaken = obstacle == null || obstacle.equals("no_point");
        if (canBeTaken) {this.addConsequences(text, crossing);}

        int textBottom = bottom;
        if (canBeTaken)
        {
            this.takeButton = this.addButton(this.getTakeText(node, id, crossing), bottom - 20, () -> screen.take(id));
            takeButton.active = obstacle == null;
            textBottom -= 24;
        }
        List<PlayerChoices.Crossing> crossings = choices.getCrossings(node);
        if (canBeTaken && crossings.size() > 1)
        {
            screen.addRenderableWidget(CycleButton.<PlayerChoices.Crossing>builder(other -> Component.literal(tree.getNode(other.path().getOtherEnd(node.id())).name()), crossing).withValues(crossings)
                    .create(x, bottom - 44, width, 20, PlayerTreeScreen.text("player.through"), (button, other) -> screen.setCrossing(other)));
            textBottom -= 24;
        }
        this.addScrollableText(text, textBottom);
    }

    // ----- texts -----

    private MutableComponent getDescription(TreeNode start)
    {
        List<TreeNode> groups = tree.nodes().stream().filter(group -> !group.isStart() && screen.getChecker().getStartsLeadingTo(group).contains(start)).toList();
        return PlayerTreeScreen.text("player.leads_to", groups.isEmpty() ? "-" : join(groups, TreeNode::name)).withStyle(ChatFormatting.GRAY);
    }

    private MutableComponent getDescription(Mutation mutation)
    {
        MutableComponent text = Component.empty();
        if (mutation.getMaxRank() > 1) {addParagraph(text, PlayerTreeScreen.text("player.rank", progress.getRank(mutation.id()), mutation.getMaxRank()).withStyle(ChatFormatting.GRAY));}
        for (String power : mutation.powers()) {addParagraph(text, getPowerName(power).append("\n").append(getPowerDescription(power).withStyle(ChatFormatting.GRAY)));}
        PowerTexts texts = new PowerTexts(tree, 3);
        List<ComposedPower> composedPowers = tree.getWorkingPowers(mutation);
        for (ComposedPower power : composedPowers)
        {
            MutableComponent description = power.text().isEmpty() ? Component.empty().append(texts.getWhen(power)).append("\n→ ").append(texts.getThen(power)) : Component.literal(power.text());
            addParagraph(text, Component.literal(power.name().isEmpty() ? "" : power.name() + "\n").append(description.withStyle(ChatFormatting.GRAY)));
        }
        if (mutation.powers().isEmpty() && composedPowers.isEmpty()) {addParagraph(text, PlayerTreeScreen.text("player.no_power").withStyle(ChatFormatting.GRAY));}
        return text;
    }

    private Component getTakeText(TreeNode node, int id, PlayerChoices.Crossing crossing)
    {
        if (choices.getLostLevels(crossing) > 0) {return PlayerTreeScreen.text("player.take_and_cut").withColor(CUT_BUTTON_COLOR);}
        if (node.isStart()) {return PlayerTreeScreen.text(progress.carriesNothing() ? "player.choose_start" : "player.join");}
        return progress.getRank(id) == 0 ? PlayerTreeScreen.text("player.take") : PlayerTreeScreen.text("player.take_rank", progress.getRank(id) + 1);
    }

    //what is cut, what is lost and what is kept
    private void addConsequences(MutableComponent text, @Nullable PlayerChoices.Crossing crossing)
    {
        if (crossing == null || crossing.cutPaths().isEmpty()) {return;}

        addParagraph(text, Component.empty().append(TreeCanvas.SCISSORS).append(" ").append(PlayerTreeScreen.text("player.cut_paths", join(crossing.cutPaths(), path -> screen.getPathName(path).getString()))).withColor(TreeCanvas.CUT_COLOR));
        if (crossing.lostNodes().isEmpty())
        {
            text.append("\n").append(PlayerTreeScreen.text("player.nothing_lost").withStyle(ChatFormatting.GRAY));
            return;
        }
        int level = progress.getLevel(), newLevel = crossing.progress().getLevel();
        String duration = LevelGauges.getDuration(tree.levels().getTimeBetween(newLevel, level) + (int) progress.time());
        text.append("\n").append(PlayerTreeScreen.text("player.lost", join(crossing.lostNodes(), TreeNode::name)).withColor(TreeCanvas.CUT_COLOR));
        text.append("\n").append(PlayerTreeScreen.text("player.lost_levels", level, newLevel, duration).withColor(TreeCanvas.CUT_COLOR));
        text.append("\n").append(PlayerTreeScreen.text("player.kept", join(tree.nodes().stream().filter(crossing.progress()::owns).toList(), TreeNode::name)).withStyle(ChatFormatting.GRAY));
    }

    private static <T> String join(List<T> list, Function<T, String> toName) {return list.stream().map(toName).collect(Collectors.joining(", "));}
    private static void addParagraph(MutableComponent text, Component paragraph) {text.append(text.getString().isEmpty() ? "" : "\n\n").append(paragraph);}

    //the rank is written like the one of an enchantment
    private String getName(Mutation mutation)
    {
        int rank = progress.getRank(mutation.id());
        return mutation.name() + (rank == 0 || mutation.getMaxRank() == 1 ? "" : " " + IntStream.range(0, rank).mapToObj(i -> "I").collect(Collectors.joining()));
    }

    private int getColor(Mutation mutation)
    {
        if (progress.getRank(mutation.id()) > 0) {return TreeCanvas.OWNED_COLOR;}
        return "other_choice".equals(choices.getObstacle(mutation.id())) ? TreeCanvas.DISABLED_COLOR : 0xFFFFFFFF;
    }

    // ----- widgets -----

    private void addTitle(String name, Identifier iconId)
    {
        ItemStack icon = TreeCanvas.getIcon(iconId);
        int iconY = y;
        screen.addRenderableOnly((graphics, mouseX, mouseY, delta) -> graphics.fakeItem(icon, x, iconY));
        MultiLineTextWidget title = new MultiLineTextWidget(x + 20, y, Component.literal(name).withStyle(ChatFormatting.BOLD), font).setMaxWidth(width - 20);
        title.setY(y + Math.max(0, (16 - title.getHeight()) / 2));
        screen.addRenderableWidget(title);
        this.y += Math.max(16, title.getHeight()) + 5;
    }

    private void addRow(RowList list, int id, Component name, Identifier icon)
    {
        list.addRow(new RowList.Row(name, () -> screen.show(id)).icon(TreeCanvas.getIcon(icon)).target(id));
    }

    private void addScrollableText(Component text, int textBottom)
    {
        screen.addRenderableWidget(new FittingMultiLineTextWidget(x - 4, y - 4, width + 4, Math.max(20, textBottom - y + 4), text, font)
        {
            @Override protected void extractBackground(GuiGraphicsExtractor graphics) {}
        });
    }
}
