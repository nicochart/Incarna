package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.LevelGauges;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.power.PlayerAbility;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

//Right part of the screen of the players : their level, or what they have selected and what it would cost
public class PlayerTreePanel extends SidePanel<PlayerTreeScreen>
{
    private static final int CUT_BUTTON_COLOR = 0xFFFF9A93;

    private final MutationTree tree;
    private final PlayerChoices choices;
    private final PlayerProgress progress;
    @Nullable private Button takeButton;
    private RowList list;

    public PlayerTreePanel(PlayerTreeScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        this.choices = screen.getChoices();
        this.tree = choices.getTree();
        this.progress = choices.getProgress();

        TreeNode node = tree.getNode(screen.getSelectedId());
        if (node == null) {this.addProgressWidgets();}
        else {this.addNodeWidgets(node);}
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
            tree.getStarts().forEach(start -> this.addNodeRow(list, start));
            return;
        }

        this.addText(PlayerTreeScreen.text("player.level", progress.getLevel()).withStyle(ChatFormatting.BOLD));
        this.addText(PlayerTreeScreen.text("player.points", progress.points()).withColor(progress.points() > 0 ? PlayerTreeCanvas.POINTS_COLOR : TreeCanvas.DISABLED_COLOR));
        LevelGauges gauges = screen.addRenderableOnly(new LevelGauges(x, y, width, true));
        this.y += gauges.getHeight() + 6;
        this.addText(PlayerTreeScreen.text("player.mutations"));
        RowList list = this.addList(listBottom);
        tree.nodes().stream().filter(progress::owns).sorted(Comparator.comparing(TreeNode::isStart).reversed()).forEach(node -> this.addNodeRow(list, node));
    }

    //what a box gives, and the button to take it : a group is taken as a whole
    private void addNodeWidgets(TreeNode node)
    {
        this.addTitle(this.getName(node), node.icon());

        String obstacle = choices.getObstacle(node.id());
        PlayerChoices.Crossing crossing = screen.getCrossing();
        List<PlayerChoices.Crossing> crossings = choices.getCrossings(node);
        boolean canBeTaken = obstacle == null || obstacle.equals("no_point"), hasSeveralWays = canBeTaken && crossings.size() > 1;
        if (canBeTaken)
        {
            this.takeButton = this.addButton(this.getTakeText(node, crossing), bottom - 20, () -> screen.take(node.id()));
            takeButton.active = obstacle == null;
        }
        if (hasSeveralWays)
        {
            screen.addRenderableWidget(CycleButton.<PlayerChoices.Crossing>builder(other -> Component.literal(tree.getNode(other.path().getOtherEnd(node.id())).name()), crossing).withValues(crossings)
                    .create(x, bottom - 44, width, 20, PlayerTreeScreen.text("player.through"), (button, other) -> screen.setCrossing(other)));
        }

        this.list = this.addList(bottom - (canBeTaken ? 24 : 0) - (hasSeveralWays ? 24 : 0)).withoutFrame();
        if (node.isStart()) {this.addLine(this.getDescription(node));}
        else {this.addMutationRows(node);}
        if (obstacle != null) {this.addLine(screen.getObstacleText(node, obstacle));}
        if (canBeTaken) {this.addConsequences(crossing);}
    }

    //the good things first, then the bad ones
    private void addMutationRows(TreeNode group)
    {
        if (tree.getMaxRank(group) > 1) {this.addLine(PlayerTreeScreen.text("player.rank", progress.getRank(group.id()), tree.getMaxRank(group)).withStyle(ChatFormatting.GRAY));}
        if (group.mutations().isEmpty()) {this.addLine(PlayerTreeScreen.text("player.no_mutation").withStyle(ChatFormatting.GRAY));}
        for (boolean isNegative : new boolean[]{false, true})
        {
            List<Mutation> mutations = tree.getMutations(group).stream().filter(mutation -> mutation.isNegative() == isNegative).toList();
            if (!mutations.isEmpty()) {this.addLine(PlayerTreeScreen.text(isNegative ? "player.suffers" : "player.gains").withColor(isNegative ? TreeCanvas.NEGATIVE_COLOR : TreeCanvas.POSITIVE_COLOR));}
            for (Mutation mutation : mutations)
            {
                list.addRow(new RowList.Row(this.getName(mutation), null).icon(TreeCanvas.getIcon(mutation.icon()), TreeCanvas.getColor(mutation)).footer(new PowerTexts(tree, 3).getDescription(mutation).withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    // ----- texts -----

    private Component getDescription(TreeNode start)
    {
        List<TreeNode> groups = tree.nodes().stream().filter(group -> !group.isStart() && screen.getChecker().getStartsLeadingTo(group).contains(start)).toList();
        return PlayerTreeScreen.text("player.leads_to", groups.isEmpty() ? "-" : join(groups, TreeNode::name)).withStyle(ChatFormatting.GRAY);
    }

    private Component getTakeText(TreeNode node, PlayerChoices.Crossing crossing)
    {
        if (choices.getLostLevels(crossing) > 0) {return PlayerTreeScreen.text("player.take_and_cut").withColor(CUT_BUTTON_COLOR);}
        if (node.isStart()) {return PlayerTreeScreen.text(progress.carriesNothing() ? "player.choose_start" : "player.join");}
        return progress.owns(node) ? PlayerTreeScreen.text("player.take_rank", progress.getRank(node.id()) + 1) : PlayerTreeScreen.text("player.take");
    }

    //what is cut, what is lost and what is kept
    private void addConsequences(PlayerChoices.Crossing crossing)
    {
        if (crossing.cutPaths().isEmpty()) {return;}

        this.addLine(Component.empty().append(TreeCanvas.SCISSORS).append(" ").append(PlayerTreeScreen.text("player.cut_paths", join(crossing.cutPaths(), path -> screen.getPathName(path).getString()))).withColor(TreeCanvas.CUT_COLOR));
        if (crossing.lostNodes().isEmpty())
        {
            this.addLine(PlayerTreeScreen.text("player.nothing_lost").withStyle(ChatFormatting.GRAY));
            return;
        }
        int level = progress.getLevel(), newLevel = crossing.progress().getLevel();
        String duration = LevelGauges.getDuration(tree.levels().getTimeBetween(newLevel, level) + (int) progress.time());
        this.addLine(PlayerTreeScreen.text("player.lost", join(crossing.lostNodes(), TreeNode::name)).withColor(TreeCanvas.CUT_COLOR));
        this.addLine(PlayerTreeScreen.text("player.lost_levels", level, newLevel, duration).withColor(TreeCanvas.CUT_COLOR));
        this.addLine(PlayerTreeScreen.text("player.kept", join(tree.nodes().stream().filter(crossing.progress()::owns).toList(), TreeNode::name)).withStyle(ChatFormatting.GRAY));
    }

    private static <T> String join(List<T> list, Function<T, String> toName) {return list.stream().map(toName).collect(Collectors.joining(", "));}

    //the rank is written like the one of an enchantment
    private String getName(TreeNode node)
    {
        int rank = progress.getRank(node.id());
        return node.name() + (rank == 0 || tree.getMaxRank(node) == 1 ? "" : " " + "I".repeat(rank));
    }

    //with the key to press if it is an ability
    private Component getName(Mutation mutation)
    {
        MutableComponent name = Component.literal(mutation.name());
        if (PlayerAbility.of(tree, mutation, 1) == null) {return name;}
        return name.append(Component.literal(" [").append(Component.keybind("key." + Incarna.MOD_ID + ".ability")).append("]").withStyle(ChatFormatting.YELLOW));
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

    private void addNodeRow(RowList list, TreeNode node)
    {
        list.addRow(new RowList.Row(Component.literal(this.getName(node)), () -> screen.show(node.id())).icon(TreeCanvas.getIcon(node.icon())).target(node.id()));
    }

    private void addLine(Component text) {list.addRow(new RowList.Row(text, null));}
}
