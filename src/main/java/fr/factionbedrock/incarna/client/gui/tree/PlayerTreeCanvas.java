package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Stream;

//The tree with what the player has (green), what they can take now (blinking), and what the selected choice would cost (red)
public class PlayerTreeCanvas extends TreeCanvas
{
    public static final int POINTS_COLOR = 0xFFF2C94C;
    private static final Identifier CHECK_SPRITE = Incarna.id("mutation_tree/check");
    private static final int CLOSED_PATH_COLOR = 0xFF4A515E;
    private static final int TAKEN_PATH_COLOR = 0xFFE6E9EF;
    private static final int FLASH_DURATION = 600; //in milliseconds

    private PlayerChoices choices;
    private Set<Integer> closedPaths;
    private final Set<Integer> freeIds = new HashSet<>(); //starting points and mutations that can be taken without losing anything
    @Nullable private PlayerChoices.Crossing crossing;
    private int flashingNodeId = 0;
    private long flashStart;

    public PlayerTreeCanvas() {super(false);}

    public void setChoices(PlayerChoices choices)
    {
        this.setTree(choices.getTree());
        this.choices = choices;
        this.crossing = null;
        this.closedPaths = tree.getPathsCutBy(choices.getProgress().paths());
        this.freeIds.clear();
        for (TreeNode node : tree.nodes())
        {
            if (choices.getCrossings(node).isEmpty() || this.getCost(node) > 0) {continue;}
            Stream<Integer> ids = node.isStart() ? Stream.of(node.id()) : node.mutations().stream().map(Mutation::id);
            ids.filter(id -> choices.getObstacle(id) == null).forEach(freeIds::add);
        }
    }

    //the way to the selected box, null if there is none
    public void setCrossing(@Nullable PlayerChoices.Crossing crossing) {this.crossing = crossing;}

    public void flash(int nodeId)
    {
        this.flashingNodeId = nodeId;
        this.flashStart = Util.getMillis();
    }

    //levels lost to enter this box
    private int getCost(TreeNode node)
    {
        List<PlayerChoices.Crossing> crossings = choices.getCrossings(node);
        if (crossings.isEmpty()) {return 0;}
        return choices.getLostLevels(crossing != null && crossings.contains(crossing) ? crossing : crossings.getFirst());
    }

    private boolean isLost(TreeNode node) {return crossing != null && crossing.lostNodes().contains(node);}
    @Override protected int getRank(Mutation mutation) {return choices.getProgress().getRank(mutation.id());}

    @Override protected PathStyle getPathStyle(TreePath path, int selectedId, Target hovered)
    {
        boolean isTaken = choices.getProgress().paths().contains(path.id()), willBeTaken = crossing != null && crossing.progress().paths().contains(path.id());
        if (crossing != null && crossing.cutPaths().contains(path)) {return new PathStyle(CUT_COLOR, 3, true, true);}
        if (willBeTaken && !isTaken) {return new PathStyle(POINTS_COLOR, 3, false, false);}
        if (isTaken) {return new PathStyle(crossing == null || willBeTaken ? TAKEN_PATH_COLOR : CUT_COLOR, 3, false, false);}
        if (closedPaths.contains(path.id())) {return new PathStyle(path.id() == hovered.id() ? PATH_COLOR : CLOSED_PATH_COLOR, 2, true, true);}
        return new PathStyle(path.id() == hovered.id() ? SELECTED_COLOR : BORDER_COLOR, 2, false, false);
    }

    @Override protected void drawNode(GuiGraphicsExtractor graphics, TreeNode node, int selectedId, Target hovered)
    {
        int blinkingColor = ARGB.srgbLerp(0.5F + 0.5F * Mth.sin(Util.getMillis() / 250.0F), BORDER_COLOR, POINTS_COLOR);
        if (this.isLost(node)) {this.drawBoxOutline(graphics, node, CUT_COLOR);}
        else if (freeIds.contains(node.id())) {this.drawBoxOutline(graphics, node, blinkingColor);}
        super.drawNode(graphics, node, selectedId, hovered);

        PlayerProgress progress = choices.getProgress();
        ScreenRectangle box = this.getBox(node);
        boolean isOwned = progress.owns(node);
        for (int i = 0; i < node.mutations().size(); i++)
        {
            int id = node.mutations().get(i).id();
            ScreenRectangle slot = this.getSlot(node, i);
            boolean isFree = freeIds.contains(id);
            if (isOwned && !isFree && progress.getRank(id) == 0) {graphics.fill(slot.left() + 1, slot.top() + 1, slot.right() - 1, slot.bottom() - 1, ARGB.color(150, BOX_COLOR));}
            if (id != selectedId && id != hovered.id() && (isFree || progress.getRank(id) > 0)) {graphics.outline(slot.left(), slot.top(), SLOT_SIZE, SLOT_SIZE, isFree ? blinkingColor : OWNED_COLOR);}
        }

        if (this.isLost(node)) {this.drawBadge(graphics, box, null, "-" + this.countLevels(node), CUT_COLOR);}
        else if (isOwned) {this.drawBadge(graphics, box, CHECK_SPRITE, "", OWNED_COLOR);}
        else if (choices.getCrossings(node).isEmpty()) {fillRounded(graphics, box.left(), box.top(), box.right(), box.bottom(), 2, ARGB.color(150, BACKGROUND_COLOR));}
        else if (this.getCost(node) > 0) {this.drawBadge(graphics, box, null, "-" + this.getCost(node), CUT_COLOR);}
        else if (!choices.getCrossings(node).getFirst().cutPaths().isEmpty()) {this.drawBadge(graphics, box, SCISSORS_SPRITE, "", PATH_COLOR);}
        if (node.id() == flashingNodeId) {this.drawFlash(graphics, box);}
    }

    private int countLevels(TreeNode node) {return node.isStart() ? 1 : node.mutations().stream().mapToInt(this::getRank).sum();}

    //on the top right corner of a box, with an image or a text
    private void drawBadge(GuiGraphicsExtractor graphics, ScreenRectangle box, @Nullable Identifier sprite, String text, int color)
    {
        int width = sprite == null ? font.width(text) + 5 : 12, left = box.right() + 5 - width, top = box.top() - 6;
        fillRounded(graphics, left - 1, top - 1, left + width + 1, top + 13, 3, BACKGROUND_COLOR);
        fillRounded(graphics, left, top, left + width, top + 12, 3, color);
        if (sprite == null) {graphics.text(font, text, left + 3, top + 2, BACKGROUND_COLOR, false);}
        else {graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, left + 2, top + 2, 8, 8, BACKGROUND_COLOR);}
    }

    //just after taking something : a frame that grows and fades
    private void drawFlash(GuiGraphicsExtractor graphics, ScreenRectangle box)
    {
        float progress = (Util.getMillis() - flashStart) / (float) FLASH_DURATION;
        if (progress >= 1.0F) {return;}
        int color = ARGB.color((int) (255 * (1.0F - progress)), OWNED_COLOR), distance = 2 + (int) (14 * progress);
        for (int i = 0; i < 2; i++) {graphics.outline(box.left() - distance - i, box.top() - distance - i, box.width() + 2 * (distance + i), box.height() + 2 * (distance + i), color);}
    }
}
