package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.LevelGauges;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.packet.MutationChoiceC2SData;
import fr.factionbedrock.incarna.tree.*;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Collectors;

//Where a player chooses their starting point and their mutations
public class PlayerTreeScreen extends TreeScreen
{
    private static final int DELAY_BETWEEN_CHOICES = 10; //in ticks, a double click must not take two things

    private static boolean openingRequested = false;

    private final PlayerTreeCanvas playerCanvas;
    private TreeChecker checker;
    private PlayerChoices choices;
    private PlayerProgress knownProgress;
    @Nullable private PlayerChoices.Crossing crossing;
    @Nullable private MutationChoiceC2SData sentChoice;
    private int delay = 0;
    private PlayerTreePanel panel;
    private boolean isMovingView = false;

    public PlayerTreeScreen() {this(new PlayerTreeCanvas());}

    //from the editor
    public PlayerTreeScreen(TreeCanvas previousCanvas, int selectedId)
    {
        this();
        canvas.copyView(previousCanvas);
        this.select(this.getTree().getNodeWith(selectedId) == null ? 0 : selectedId);
    }

    private PlayerTreeScreen(PlayerTreeCanvas canvas)
    {
        super(canvas);
        wasEditing = false;
        this.playerCanvas = canvas;
        this.updateChoices();
    }

    //at the first connection : opened as soon as the world is displayed
    public static void requestOpening(boolean isRequested) {openingRequested = isRequested;}

    public static void openIfRequested(Minecraft minecraft)
    {
        if (!openingRequested || minecraft.player == null) {return;}
        if (minecraft.gui.screen() == null) {minecraft.gui.setScreen(new PlayerTreeScreen());}
        if (minecraft.gui.screen() instanceof PlayerTreeScreen) {openingRequested = false;}
    }

    @Override public MutationTree getTree() {return choices.getTree();}
    @Override protected SidePanel<?> getPanel() {return panel;}
    public PlayerChoices getChoices() {return choices;}
    public TreeChecker getChecker() {return checker;}
    @Nullable public PlayerChoices.Crossing getCrossing() {return crossing;}
    public boolean canCheat() {return PlayerHelper.canEditMutationTree(this.minecraft.player);}

    // ----- widgets -----

    @Override protected void init()
    {
        canvas.setArea(0, TOOLBAR_HEIGHT, this.width - PANEL_WIDTH, this.height);
        this.addIconButton(2, "show_everything", "◎", canvas::showEverything);
        int right = this.width - 2;
        if (this.canCheat())
        {
            int editWidth = this.font.width(text("edit")) + 10;
            right -= editWidth;
            this.addRenderableWidget(Button.builder(text("edit"), button -> this.minecraft.gui.setScreen(new MutationTreeScreen(canvas, selectedId))).bounds(right, 2, editWidth, 20).build());
        }

        if (!this.getTree().getStarts().isEmpty())
        {
            PlayerProgress progress = choices.getProgress();
            Component points = text("player.points", progress.points()).withColor(progress.points() > 0 ? PlayerTreeCanvas.POINTS_COLOR : TreeCanvas.DISABLED_COLOR);
            int x = this.addToolbarText(28, text("player.level", progress.getLevel()));
            int gaugesWidth = Math.clamp(right - x - this.font.width(points) - 16, 30, 100);
            this.addRenderableOnly(new LevelGauges(x, 6, gaugesWidth, false));
            this.addToolbarText(x + gaugesWidth + 8, points);
        }
        this.panel = new PlayerTreePanel(this, this.width - PANEL_WIDTH + 6, TOOLBAR_HEIGHT + 6, PANEL_WIDTH - 12, this.height - 4);
    }

    private int addToolbarText(int x, Component text)
    {
        StringWidget widget = this.addRenderableWidget(new StringWidget(x, 8, this.font.width(text), 9, text, this.font));
        return widget.getRight() + 8;
    }

    // ----- progress -----

    private void updateChoices()
    {
        MutationTree tree = ServerLoadedTree.TREE;
        this.knownProgress = PlayerHelper.getPlayerProgress(Minecraft.getInstance().player);
        this.choices = new PlayerChoices(tree, knownProgress.adaptedTo(tree)); //a new tree arrives before the progress that goes with it
        if (checker == null || checker.getTree() != tree) {this.checker = new TreeChecker(tree);}
        canvas.setChecker(checker);
        playerCanvas.setChoices(choices);
        this.select(tree.getNodeWith(selectedId) == null ? 0 : selectedId);
    }

    @Override public void tick()
    {
        if (delay > 0) {delay--;}
        PlayerProgress progress = PlayerHelper.getPlayerProgress(this.minecraft.player);
        if (this.getTree() == ServerLoadedTree.TREE && progress.carriesTheSameAs(knownProgress)) {return;}

        this.updateChoices();
        if (sentChoice != null && (choices.getProgress().getRank(sentChoice.id()) == sentChoice.rank() || choices.getProgress().start() == sentChoice.id())) {this.onChoiceMade();}
    }

    private void onChoiceMade()
    {
        playerCanvas.flash(this.getTree().getNodeWith(sentChoice.id()).id());
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1.2F));
        if (sentChoice.lostLevels() > 0) {this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_BREAK, 0.8F));}
        this.sentChoice = null;
    }

    public void take(int id)
    {
        int level = choices.getProgress().getLevel(), lostLevels = choices.getLostLevels(crossing);
        MutationChoiceC2SData choice = new MutationChoiceC2SData(id, choices.getProgress().getRank(id) + 1, crossing.getPathId(), lostLevels);
        String lostNames = crossing.lostNodes().stream().map(TreeNode::name).collect(Collectors.joining(", "));
        if (lostLevels == 0) {this.send(choice);}
        else {this.ask("player.cut", text("player.cut.question", lostNames, level, level - lostLevels), "player.take_and_cut", () -> this.send(choice));}
    }

    private void send(MutationChoiceC2SData choice)
    {
        this.sentChoice = choice;
        this.delay = DELAY_BETWEEN_CHOICES;
        ClientPlayNetworking.send(choice);
    }

    public void gainLevel() {ClientPlayNetworking.send(new IncarnaData("gain_level"));}

    public void restart() {this.ask("player.restart", text("player.restart.question"), "player.restart", () -> ClientPlayNetworking.send(new IncarnaData("restart")));}

    private void ask(String title, Component question, String confirmation, Runnable onConfirmed)
    {
        this.minecraft.gui.setScreen(new ConfirmScreen(isConfirmed ->
        {
            this.minecraft.gui.setScreen(this);
            if (isConfirmed) {onConfirmed.run();}
        }, text(title), question, text(confirmation), CommonComponents.GUI_CANCEL));
    }

    // ----- selection -----

    @Override public void select(int id)
    {
        TreeNode node = this.getTree().getNodeWith(id);
        boolean hasOneMutation = node != null && node.id() == id && node.mutations().size() == 1;
        super.select(hasOneMutation ? node.mutations().getFirst().id() : id);
        this.setCrossing(node == null || choices.getCrossings(node).isEmpty() ? null : choices.getCrossings(node).getFirst());
    }

    public void setCrossing(@Nullable PlayerChoices.Crossing crossing)
    {
        this.crossing = crossing;
        playerCanvas.setCrossing(crossing);
        this.requestRefresh();
    }

    // ----- mouse -----

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (super.mouseClicked(event, doubleClick)) {return true;}
        if (!canvas.contains(event.x(), event.y())) {return false;}

        this.clearFocus();
        this.dragDistance = 0;
        this.isMovingView = true;
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if (!isMovingView) {return super.mouseDragged(event, dx, dy);}
        this.dragDistance += Math.hypot(dx, dy);
        canvas.move(dx, dy);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        if (isMovingView && !this.hasMoved())
        {
            TreeCanvas.Target target = canvas.getTarget(event.x(), event.y());
            this.select(target.type() == TreeCanvas.TargetType.PATH ? 0 : target.id());
        }
        this.isMovingView = false;
        return super.mouseReleased(event);
    }

    // ----- drawing -----

    @Override protected boolean isMouseBusy() {return isMovingView && this.hasMoved();}

    @Override protected void drawTree(GuiGraphicsExtractor graphics, TreeCanvas.Target target, int mouseX, int mouseY)
    {
        canvas.drawPaths(graphics, selectedId, target);
        canvas.drawNodes(graphics, selectedId, target);
        if (panel.getTakeButton() != null && delay > 0) {panel.getTakeButton().active = false;}
        else if (panel.getTakeButton() != null) {panel.getTakeButton().active = choices.getObstacle(selectedId) == null;}
    }

    @Override protected Component getHint(TreeCanvas.Target target, int mouseX, int mouseY)
    {
        if (this.getTree().getStarts().isEmpty()) {return text("empty.not_editable");}
        return text(choices.getProgress().carriesNothing() ? "player.choose_start.hint" : "hint.move");
    }

    @Override protected List<Component> getTooltip(TreeCanvas.Target target)
    {
        TreeNode node = this.getTree().getNodeWith(target.id());
        boolean isInPanel = node != null && node == this.getTree().getNodeWith(selectedId) && (target.id() == selectedId || target.id() == node.id());
        if (isInPanel) {return List.of();}
        List<Component> lines = super.getTooltip(target);
        if (node == null) {return lines;}
        if (node.id() == target.id()) {lines.add(Component.literal(node.name()));}

        //a mutation that is owned or excluded, or else the state of the whole box
        String obstacle = String.valueOf(choices.getObstacle(target.id()));
        boolean isAboutMutation = !this.isLost(node) && List.of("owned", "max_rank", "other_choice").contains(obstacle);
        lines.add(isAboutMutation ? this.getObstacleText(node, target.id(), obstacle) : this.getState(node));
        return lines;
    }

    // ----- texts -----

    private boolean isLost(TreeNode node) {return crossing != null && crossing.lostNodes().contains(node);}

    //whether a box is owned, can be entered, and at what cost
    public Component getState(TreeNode node)
    {
        if (this.isLost(node)) {return text("player.state.will_be_lost").withColor(TreeCanvas.CUT_COLOR);}
        if (choices.getProgress().owns(node)) {return text(node.isStart() ? "player.obstacle.owned_start" : "player.obstacle.owned").withColor(TreeCanvas.OWNED_COLOR);}
        if (choices.getCrossings(node).isEmpty()) {return this.getObstacleText(node, node.id(), node.isStart() ? choices.getObstacle(node.id()) : choices.getProgress().carriesNothing() ? "no_start" : "no_path");}

        PlayerChoices.Crossing cheapest = choices.getCrossings(node).getFirst();
        if (!cheapest.lostNodes().isEmpty()) {return text("player.state.cost", choices.getLostLevels(cheapest)).withColor(TreeCanvas.CUT_COLOR);}
        return text(cheapest.cutPaths().isEmpty() ? "player.state.available" : "player.state.cuts").withStyle(ChatFormatting.GRAY);
    }

    public Component getObstacleText(TreeNode node, int id, String obstacle)
    {
        PlayerProgress progress = choices.getProgress();
        String otherName = switch (obstacle)
        {
            case "other_start" -> this.getTree().getNode(progress.start()).name();
            case "other_choice" -> node.mutations().stream().filter(mutation -> progress.getRank(mutation.id()) > 0).map(Mutation::name).collect(Collectors.joining(", "));
            default -> "";
        };
        boolean isOwned = progress.start() == id || progress.getRank(id) > 0;
        return text("player.obstacle." + obstacle, otherName).withColor(obstacle.equals("no_point") ? PlayerTreeCanvas.POINTS_COLOR : isOwned ? TreeCanvas.OWNED_COLOR : TreeCanvas.DISABLED_COLOR);
    }
}
