package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;

import java.util.List;

//Draws the tree, and tells what is under the mouse.
//The camera (center + zoom) converts the coordinates of the tree into coordinates of the screen
public class TreeCanvas
{
    public static final int CUT_COLOR = 0xFFF0625A;
    public static final int SELECTED_COLOR = 0xFFFFFFFF;
    public static final int OWNED_COLOR = 0xFF7FD36B;
    public static final int POSITIVE_COLOR = 0xFF7FD36B;
    public static final int NEGATIVE_COLOR = 0xFFF0625A;
    public static final int DISABLED_COLOR = 0xFFA8A8A8;
    protected static final Identifier SCISSORS_SPRITE = Incarna.id("mutation_tree/scissors");
    public static final Component SCISSORS = Component.object(new AtlasSprite(AtlasIds.GUI, SCISSORS_SPRITE), Component.literal("✂"));
    protected static final int BACKGROUND_COLOR = 0xFF16181D;
    private static final int GRID_COLOR = 0x0AFFFFFF;
    protected static final int BOX_COLOR = 0xFF282C35;
    protected static final int BORDER_COLOR = 0xFF667083;
    private static final int SLOT_COLOR = 0xFF191B21;
    protected static final int PATH_COLOR = 0xFF97A1B3;
    private static final int LIGHT_TEXT_COLOR = 0xFFB4BCCB;

    private static final int GRID_SIZE = 8;
    protected static final int SLOT_SIZE = 18;
    private static final int SLOTS_PER_ROW = 5;
    private static final int HEADER_HEIGHT = 24;
    private static final Component START_TEXT = Component.translatable("gui."+Incarna.MOD_ID+".mutation_tree.start");

    private final Minecraft minecraft = Minecraft.getInstance();
    protected final Font font = minecraft.font;
    private final boolean editable;
    protected MutationTree tree = MutationTree.EMPTY;
    private int selectedMutationId = 0; //in the selected group
    private TreeChecker checker = new TreeChecker(tree);

    private int left, top, right, bottom;
    private double centerX, centerY;
    private int zoom; //size in real pixels of one pixel of the tree : always a whole number, so that the textures stay sharp
    private int guiScale;

    public TreeCanvas(boolean editable) {this.editable = editable;}

    public void setTree(MutationTree tree) {this.tree = tree;}
    public void setChecker(TreeChecker checker) {this.checker = checker;}
    public void setSelectedMutation(int id) {this.selectedMutationId = id;}

    //same place and same zoom as another canvas
    public void copyView(TreeCanvas other)
    {
        this.guiScale = other.guiScale;
        this.zoom = other.zoom;
        this.centerOn(other.centerX, other.centerY);
    }

    public void setArea(int left, int top, int right, int bottom)
    {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        if (this.guiScale != minecraft.getWindow().getGuiScale()) {this.showEverything();}
    }

    // ----- camera -----

    private float getScale() {return zoom / (float) guiScale;}
    private float getOriginX() {return Math.round(((left + right) / 2.0D - centerX * getScale()) * guiScale) / (float) guiScale;}
    private float getOriginY() {return Math.round(((top + bottom) / 2.0D - centerY * getScale()) * guiScale) / (float) guiScale;}
    public double toTreeX(double x) {return (x - getOriginX()) / getScale();}
    public double toTreeY(double y) {return (y - getOriginY()) / getScale();}
    public static int snapToGrid(double coordinate) {return (int) Math.round(coordinate / GRID_SIZE) * GRID_SIZE;}

    public void move(double x, double y)
    {
        this.centerX -= x / getScale();
        this.centerY -= y / getScale();
    }

    public void centerOn(double treeX, double treeY)
    {
        this.centerX = treeX;
        this.centerY = treeY;
    }

    //what is under the mouse stays under the mouse
    public void zoom(int steps, double mouseX, double mouseY)
    {
        double treeX = this.toTreeX(mouseX), treeY = this.toTreeY(mouseY);
        this.zoom = Math.clamp(zoom + steps, 1, 3 * guiScale);
        this.centerX += treeX - this.toTreeX(mouseX);
        this.centerY += treeY - this.toTreeY(mouseY);
    }

    public void showEverything()
    {
        this.guiScale = minecraft.getWindow().getGuiScale();
        this.zoom = guiScale > 2 ? guiScale - 1 : guiScale; //a bit smaller than the rest of the screen when there is room for it
        this.centerOn(0, 0);
        if (tree.nodes().isEmpty()) {return;}

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (TreeNode node : tree.nodes())
        {
            ScreenRectangle box = this.getBox(node);
            minX = Math.min(minX, box.left() - 12);
            minY = Math.min(minY, box.top() - 12);
            maxX = Math.max(maxX, box.right() + 12);
            maxY = Math.max(maxY, box.bottom() + 12);
        }
        this.centerOn((minX + maxX) / 2.0D, (minY + maxY) / 2.0D);
        while (zoom > 1 && ((maxX - minX) * getScale() > right - left || (maxY - minY) * getScale() > bottom - top)) {zoom--;}
    }

    // ----- what is where -----

    public boolean contains(double mouseX, double mouseY) {return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;}

    public boolean isVisible(TreeNode node)
    {
        ScreenRectangle box = this.getBox(node);
        return box.left() >= this.toTreeX(left) && box.right() <= this.toTreeX(right) && box.top() >= this.toTreeY(top) && box.bottom() <= this.toTreeY(bottom);
    }

    private int getSlotCount(TreeNode group) {return group.mutations().size() + (editable ? 1 : 0);}

    protected ScreenRectangle getBox(TreeNode node)
    {
        int width = Math.max(60, font.width(node.name()) + 30), height = HEADER_HEIGHT;
        if (node.isStart())
        {
            width = Math.max(width, font.width(START_TEXT) + 30);
        }
        else
        {
            int slots = this.getSlotCount(node), rows = Mth.positiveCeilDiv(slots, SLOTS_PER_ROW);
            width = Math.max(width, Math.min(slots, SLOTS_PER_ROW) * SLOT_SIZE + 8);
            if (rows > 0) {height += rows * SLOT_SIZE + 5;}
        }
        width += width % 2;
        return new ScreenRectangle(node.x() - width / 2, node.y() - height / 2, width, height);
    }

    protected ScreenRectangle getSlot(TreeNode group, int index)
    {
        ScreenRectangle box = this.getBox(group);
        int firstX = box.left() + (box.width() - Math.min(this.getSlotCount(group), SLOTS_PER_ROW) * SLOT_SIZE) / 2;
        return new ScreenRectangle(firstX + index % SLOTS_PER_ROW * SLOT_SIZE, box.top() + HEADER_HEIGHT + index / SLOTS_PER_ROW * SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
    }

    //the small "+" under a box, from which a path can be drawn
    private ScreenRectangle getPathHandle(TreeNode node) {return new ScreenRectangle(node.x() - 5, this.getBox(node).bottom() - 4, 10, 10);}

    public Target getTarget(double mouseX, double mouseY)
    {
        if (!this.contains(mouseX, mouseY)) {return Target.NOTHING;}
        int x = Mth.floor(this.toTreeX(mouseX)), y = Mth.floor(this.toTreeY(mouseY));

        for (TreeNode node : tree.nodes().reversed())
        {
            if (editable && this.getPathHandle(node).containsPoint(x, y)) {return new Target(TargetType.PATH_HANDLE, node.id(), 0);}
            if (!this.getBox(node).containsPoint(x, y)) {continue;}

            for (int i = 0; !node.isStart() && i < this.getSlotCount(node); i++)
            {
                if (!this.getSlot(node, i).containsPoint(x, y)) {continue;}
                return i < node.mutations().size() ? new Target(TargetType.MUTATION, node.id(), tree.getMutations(node).get(i).id()) : new Target(TargetType.ADD_MUTATION, node.id(), 0);
            }
            return new Target(TargetType.NODE, node.id(), 0);
        }

        TreePath closestPath = null;
        double closestDistance = 5.0D / getScale();
        for (TreePath path : tree.paths())
        {
            double distance = this.getDistanceTo(path, this.toTreeX(mouseX), this.toTreeY(mouseY));
            if (distance < closestDistance)
            {
                closestDistance = distance;
                closestPath = path;
            }
        }
        return closestPath == null ? Target.NOTHING : new Target(TargetType.PATH, closestPath.id(), 0);
    }

    @Nullable public TreeNode getNodeAt(double mouseX, double mouseY) {return tree.getNode(this.getTarget(mouseX, mouseY).id());}

    private double getDistanceTo(TreePath path, double x, double y)
    {
        TreeNode from = tree.getNode(path.from()), to = tree.getNode(path.to());
        double pathX = to.x() - from.x(), pathY = to.y() - from.y();
        double progress = Math.clamp(((x - from.x()) * pathX + (y - from.y()) * pathY) / Math.max(1.0D, pathX * pathX + pathY * pathY), 0.0D, 1.0D);
        return Math.hypot(from.x() + progress * pathX - x, from.y() + progress * pathY - y);
    }

    //middle of the part of the path that isn't hidden by the boxes
    private Vector2f getMiddle(TreePath path)
    {
        TreeNode from = tree.getNode(path.from()), to = tree.getNode(path.to());
        float hiddenStart = this.getHiddenPart(this.getBox(from), to.x() - from.x(), to.y() - from.y());
        float hiddenEnd = this.getHiddenPart(this.getBox(to), to.x() - from.x(), to.y() - from.y());
        float progress = hiddenStart + hiddenEnd < 1.0F ? (1.0F + hiddenStart - hiddenEnd) / 2.0F : 0.5F;
        return new Vector2f(Mth.lerp(progress, from.x(), to.x()), Mth.lerp(progress, from.y(), to.y()));
    }

    private float getHiddenPart(ScreenRectangle box, int pathX, int pathY)
    {
        return Math.min(pathX == 0 ? 1.0F : box.width() / 2.0F / Math.abs(pathX), pathY == 0 ? 1.0F : box.height() / 2.0F / Math.abs(pathY));
    }

    // ----- drawing -----

    //Between startDrawing and endDrawing, everything is drawn with the coordinates of the tree.
    //Each box and each pair of scissors has its own stratum : the game compares everything it draws with the rest of the stratum, a big tree would be slow
    public void startDrawing(GuiGraphicsExtractor graphics)
    {
        graphics.enableScissor(left, top, right, bottom);
        graphics.fill(left, top, right, bottom, BACKGROUND_COLOR);
        graphics.pose().pushMatrix();
        graphics.pose().translate(this.getOriginX(), this.getOriginY());
        graphics.pose().scale(this.getScale(), this.getScale());
    }

    public void endDrawing(GuiGraphicsExtractor graphics)
    {
        graphics.pose().popMatrix();
        graphics.disableScissor();
    }

    public void drawPaths(GuiGraphicsExtractor graphics, int selectedId, Target hovered)
    {
        this.drawTerritories(graphics);
        this.drawGrid(graphics);

        for (TreePath path : tree.paths())
        {
            PathStyle style = this.getPathStyle(path, selectedId, hovered);
            TreeNode from = tree.getNode(path.from()), to = tree.getNode(path.to());
            this.drawLine(graphics, from.x(), from.y(), to.x(), to.y(), style.thickness(), style.color(), style.isDashed());
        }
        for (TreePath path : tree.paths())
        {
            PathStyle style = this.getPathStyle(path, selectedId, hovered);
            if (!style.hasScissors()) {continue;}
            graphics.nextStratum();
            this.drawScissors(graphics, this.getMiddle(path), style.color());
        }
    }

    //the selected path (or the one under the mouse) shows the paths it cuts
    protected PathStyle getPathStyle(TreePath path, int selectedId, Target hovered)
    {
        TreePath mainPath = tree.getPath(selectedId) != null ? tree.getPath(selectedId) : tree.getPath(hovered.id());
        boolean isMain = path == mainPath, isCut = mainPath != null && tree.areCut(mainPath.id(), path.id());
        int color = isCut ? CUT_COLOR : isMain || path.id() == hovered.id() ? SELECTED_COLOR : PATH_COLOR;
        return new PathStyle(color, isMain ? 3 : 2, isCut, tree.hasCuts(path.id()));
    }

    public void drawNodes(GuiGraphicsExtractor graphics, int selectedId, Target hovered)
    {
        for (TreeNode node : tree.nodes())
        {
            graphics.nextStratum();
            this.drawNode(graphics, node, selectedId, hovered);
        }
        graphics.nextStratum();
        for (TreeNode node : tree.nodes())
        {
            if (editable && (node.id() == selectedId || node.id() == hovered.id())) {this.drawPathHandle(graphics, node, hovered.type() == TargetType.PATH_HANDLE && node.id() == hovered.id());}
        }
    }

    private void drawGrid(GuiGraphicsExtractor graphics)
    {
        int step = getScale() < 0.5F ? 8 * GRID_SIZE : 2 * GRID_SIZE;
        int minX = Mth.floor(this.toTreeX(left)), maxX = Mth.ceil(this.toTreeX(right)), minY = Mth.floor(this.toTreeY(top)), maxY = Mth.ceil(this.toTreeY(bottom));
        for (int x = Math.floorDiv(minX, step) * step; x < maxX; x += step) {graphics.fill(x, minY, x + 1, maxY, GRID_COLOR);}
        for (int y = Math.floorDiv(minY, step) * step; y < maxY; y += step) {graphics.fill(minX, y, maxX, y + 1, GRID_COLOR);}
    }

    //behind each box : the colors of the starting points that can have it
    private void drawTerritories(GuiGraphicsExtractor graphics)
    {
        for (TreePath path : tree.paths())
        {
            TreeNode from = tree.getNode(path.from()), to = tree.getNode(path.to());
            List<DyeColor> colors = this.getColors(from);
            if (colors.size() == 1 && colors.equals(this.getColors(to))) {this.drawLine(graphics, from.x(), from.y(), to.x(), to.y(), 24, getTerritoryColor(colors.getFirst()), false);}
        }
        for (TreeNode node : tree.nodes())
        {
            ScreenRectangle box = this.getBox(node);
            int x = box.left() - 10, y = box.top() - 10, width = box.width() + 20, height = box.height() + 20;
            List<DyeColor> colors = this.getColors(node);
            graphics.nextStratum();
            for (int count = colors.size(); count > 0; count--) //each color is drawn over the left part of the previous one
            {
                graphics.enableScissor(x - 2, y - 2, count == colors.size() ? x + width + 2 : x + width * count / colors.size(), y + height + 2);
                fillRounded(graphics, x, y, x + width, y + height, 4, getTerritoryColor(colors.get(count - 1)));
                graphics.disableScissor();
            }
        }
    }

    private List<DyeColor> getColors(TreeNode node) {return node.isStart() ? List.of(node.color()) : checker.getStartsLeadingTo(node).stream().map(TreeNode::color).toList();}
    private static int getTerritoryColor(DyeColor color) {return ARGB.srgbLerp(0.2F, BACKGROUND_COLOR, color.getTextureDiffuseColor());}

    protected void drawNode(GuiGraphicsExtractor graphics, TreeNode node, int selectedId, Target hovered)
    {
        ScreenRectangle box = this.getBox(node);
        List<DyeColor> colors = this.getColors(node);
        int borderColor = colors.size() == 1 ? colors.getFirst().getTextureDiffuseColor() : BORDER_COLOR;
        if (node.id() == hovered.id()) {borderColor = ARGB.srgbLerp(0.5F, borderColor, SELECTED_COLOR);}
        if (node.id() == selectedId) {this.drawBoxOutline(graphics, node, SELECTED_COLOR);}

        fillRounded(graphics, box.left(), box.top(), box.right(), box.bottom(), 2, borderColor);
        fillRounded(graphics, box.left() + 1, box.top() + 1, box.right() - 1, box.bottom() - 1, 1, node.isStart() ? ARGB.srgbLerp(0.3F, BOX_COLOR, node.color().getTextureDiffuseColor()) : BOX_COLOR);
        this.drawHeader(graphics, node, box);

        List<Mutation> mutations = tree.getMutations(node);
        for (int i = 0; i < mutations.size(); i++)
        {
            Mutation mutation = mutations.get(i);
            ScreenRectangle slot = this.getSlot(node, i);
            boolean isSelected = node.id() == selectedId && mutation.id() == selectedMutationId, isHovered = mutation.id() == hovered.mutationId();
            drawFramedIcon(graphics, getIcon(mutation.icon()), slot.left(), slot.top(), isSelected ? SELECTED_COLOR : isHovered ? ARGB.srgbLerp(0.6F, getColor(mutation), SELECTED_COLOR) : getColor(mutation));
        }
        if (editable && !node.isStart()) {this.drawAddSlot(graphics, this.getSlot(node, mutations.size()), hovered.type() == TargetType.ADD_MUTATION && hovered.id() == node.id());}
    }

    private void drawAddSlot(GuiGraphicsExtractor graphics, ScreenRectangle slot, boolean isHovered)
    {
        graphics.fill(slot.left(), slot.top(), slot.right(), slot.bottom(), SLOT_COLOR);
        graphics.outline(slot.left(), slot.top(), SLOT_SIZE, SLOT_SIZE, isHovered ? PATH_COLOR : BOX_COLOR);
        graphics.centeredText(font, "+", slot.left() + SLOT_SIZE / 2, slot.top() + 5, isHovered ? SELECTED_COLOR : BORDER_COLOR);
    }

    private void drawHeader(GuiGraphicsExtractor graphics, TreeNode node, ScreenRectangle box)
    {
        int ranks = node.isStart() ? 1 : tree.getMaxRank(node);
        graphics.fakeItem(getIcon(node.icon()), box.left() + 5, box.top() + 4);
        graphics.text(font, node.name(), box.left() + 25, box.top() + (node.isStart() ? 3 : ranks > 1 ? 5 : 8), SELECTED_COLOR, false);
        if (node.isStart()) {graphics.text(font, START_TEXT, box.left() + 25, box.top() + 13, LIGHT_TEXT_COLOR, false);}

        //one small bar for each rank, lit if the player has it
        for (int i = 0; ranks > 1 && i < ranks; i++) {graphics.fill(box.left() + 25 + i * 9, box.top() + 16, box.left() + 32 + i * 9, box.top() + 18, i < this.getRank(node) ? OWNED_COLOR : BORDER_COLOR);}
    }

    protected int getRank(TreeNode group) {return 0;}

    private void drawPathHandle(GuiGraphicsExtractor graphics, TreeNode node, boolean isHovered)
    {
        ScreenRectangle handle = this.getPathHandle(node);
        fillRounded(graphics, handle.left(), handle.top(), handle.right(), handle.bottom(), 2, isHovered ? SELECTED_COLOR : PATH_COLOR);
        graphics.fill(handle.left() + 2, handle.top() + 4, handle.right() - 2, handle.top() + 6, BOX_COLOR);
        graphics.fill(handle.left() + 4, handle.top() + 2, handle.left() + 6, handle.bottom() - 2, BOX_COLOR);
    }

    private void drawScissors(GuiGraphicsExtractor graphics, Vector2f position, int color)
    {
        graphics.pose().pushMatrix();
        graphics.pose().translate(Math.round(position.x()), Math.round(position.y()));
        fillRounded(graphics, -7, -7, 7, 7, 3, color);
        fillRounded(graphics, -6, -6, 6, 6, 2, BOX_COLOR);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCISSORS_SPRITE, -4, -4, 8, 8, color);
        graphics.pose().popMatrix();
    }

    protected void drawBoxOutline(GuiGraphicsExtractor graphics, TreeNode node, int color)
    {
        ScreenRectangle box = this.getBox(node);
        fillRounded(graphics, box.left() - 2, box.top() - 2, box.right() + 2, box.bottom() + 2, 3, color);
        fillRounded(graphics, box.left() - 1, box.top() - 1, box.right() + 1, box.bottom() + 1, 2, BACKGROUND_COLOR);
    }

    //a box that isn't placed yet
    public void drawGhost(GuiGraphicsExtractor graphics, TreeNode node)
    {
        ScreenRectangle box = this.getBox(node);
        fillRounded(graphics, box.left(), box.top(), box.right(), box.bottom(), 2, 0x70FFFFFF);
        this.drawHeader(graphics, node, box);
    }

    public void drawNewPath(GuiGraphicsExtractor graphics, TreeNode from, double mouseX, double mouseY, int color)
    {
        this.drawLine(graphics, from.x(), from.y(), (float) this.toTreeX(mouseX), (float) this.toTreeY(mouseY), 2, color, false);
    }

    private void drawLine(GuiGraphicsExtractor graphics, float fromX, float fromY, float toX, float toY, int thickness, int color, boolean dashed)
    {
        int length = Math.round((float) Math.hypot(toX - fromX, toY - fromY));
        graphics.pose().pushMatrix();
        graphics.pose().translate(fromX, fromY);
        graphics.pose().rotate((float) Math.atan2(toY - fromY, toX - fromX));
        graphics.pose().translate(0.0F, -thickness / 2.0F);
        if (!dashed) {graphics.fill(0, 0, length, thickness, color);}
        for (int x = 0; dashed && x < length; x += 9) {graphics.fill(x, 0, Math.min(x + 5, length), thickness, color);}
        graphics.pose().popMatrix();
    }

    protected static void fillRounded(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int radius, int color)
    {
        graphics.fill(left, top + radius, right, bottom - radius, color);
        for (int i = 0; i < radius; i++)
        {
            int inset = radius - i - (i > 0 && radius > 2 ? 1 : 0);
            graphics.fill(left + inset, top + i, right - inset, top + i + 1, color);
            graphics.fill(left + inset, bottom - i - 1, right - inset, bottom - i, color);
        }
    }

    //the mutations that help the player are green, the other ones are red
    public static int getColor(Mutation mutation) {return mutation.isNegative() ? NEGATIVE_COLOR : POSITIVE_COLOR;}

    public static void drawFramedIcon(GuiGraphicsExtractor graphics, ItemStack icon, int x, int y, int frameColor)
    {
        graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_COLOR);
        graphics.outline(x, y, SLOT_SIZE, SLOT_SIZE, frameColor);
        graphics.fakeItem(icon, x + 1, y + 1);
    }

    //the item may come from a mod that isn't installed anymore
    public static ItemStack getIcon(Identifier id) {return BuiltInRegistries.ITEM.getOptional(id).map(Item::getDefaultInstance).orElseGet(Items.BARRIER::getDefaultInstance);}

    protected record PathStyle(int color, int thickness, boolean isDashed, boolean hasScissors) {}

    public enum TargetType {NOTHING, NODE, PATH_HANDLE, MUTATION, ADD_MUTATION, PATH}

    //id : a node, or a path for PATH. mutationId : only for MUTATION
    public record Target(TargetType type, int id, int mutationId)
    {
        public static final Target NOTHING = new Target(TargetType.NOTHING, 0, 0);
    }
}
