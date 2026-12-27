package fr.factionbedrock.incarna.client.gui;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.client.gui.tree.RowList;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.packet.AbilityChoiceC2SData;
import fr.factionbedrock.incarna.power.PlayerAbility;
import fr.factionbedrock.incarna.power.PowerCooldown;
import fr.factionbedrock.incarna.registry.IncarnaAttachments;
import fr.factionbedrock.incarna.tree.ServerLoadedTree;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;

//Choice of the ability of the key, open as long as the key is held. The player can go on walking
public class AbilityWheelScreen extends Screen
{
    private static final int MIN_RADIUS = 55, RING_WIDTH = 30, ICON_SPACE = 26;
    private static final int STILL_RADIUS = 14; //so close to the middle, the mouse doesn't point at anything
    private static final int CENTER = -1, OUTSIDE = -2; //parts of the wheel that aren't an ability
    private static final int CENTER_COLOR = 0xC816181D, PART_COLOR = 0xD8282C35, POINTED_COLOR = 0xF0667083;
    private static final int READY_COLOR = 0xFF7FD36B, COOLDOWN_COLOR = 0xFFE8B84B;

    private List<PlayerAbility> abilities;
    private List<Line> wheel = List.of();
    private List<List<FormattedCharSequence>> descriptions = List.of();
    private int radius; //of the circle of the icons

    public AbilityWheelScreen(List<PlayerAbility> abilities)
    {
        super(text("title"));
        this.abilities = abilities;
    }

    private static MutableComponent text(String key, Object ... values) {return Component.translatable("gui." + Incarna.MOD_ID + ".ability_wheel." + key, values);}

    @Override protected void init()
    {
        KeyMapping.setAll(); //the game has just released every key
        KeyMapping.restoreToggleStatesOnScreenClosed();
        int maxRadius = (Math.min(this.width, this.height) - RING_WIDTH) / 2 - 4;
        this.radius = Math.min(maxRadius, Math.max(MIN_RADIUS, (int) (abilities.size() * ICON_SPACE / Mth.TWO_PI)));
        this.wheel = this.createWheel();
        int maxWidth = Math.clamp(this.width / 2 - this.getDescriptionDistance() - 8, 80, 170);
        this.descriptions = abilities.stream().map(ability -> RowList.split(this.getDescription(ability).withStyle(ChatFormatting.GRAY), maxWidth, 12)).toList();
    }

    //an ability can be gained or lost in the meantime
    @Override public void tick()
    {
        KeyMapping.setAll();
        List<PlayerAbility> newAbilities = PlayerHelper.getAbilities(minecraft.player);
        if (newAbilities.size() < 2) {this.onClose();}
        else if (!newAbilities.equals(abilities))
        {
            this.abilities = newAbilities;
            this.rebuildWidgets();
        }
    }

    // ----- what is where : the coordinates begin in the middle of the wheel -----

    //the game can't draw a circle : the wheel is made of horizontal lines
    private List<Line> createWheel()
    {
        List<Line> lines = new ArrayList<>();
        int end = radius + RING_WIDTH / 2;
        for (int y = -end; y < end; y++)
        {
            int part = OUTSIDE, start = -end;
            for (int x = -end; x <= end; x++)
            {
                int newPart = x == end ? OUTSIDE : this.getPart(x, y);
                if (newPart == part) {continue;}
                if (part != OUTSIDE) {lines.add(new Line(part, y, start, x));}
                part = newPart;
                start = x;
            }
        }
        return lines;
    }

    //CENTER, OUTSIDE, or the index of an ability. There is a small space between them
    private int getPart(int x, int y)
    {
        double distance = Math.hypot(x + 0.5, y + 0.5) - radius;
        if (Math.abs(distance) > RING_WIDTH / 2.0) {return distance < -RING_WIDTH / 2.0 - 2 ? CENTER : OUTSIDE;}
        double turn = this.getTurn(x + 0.5, y + 0.5), spaceToLimit = (0.5 - Math.abs(turn - Math.round(turn))) / abilities.size() * 2 * Math.PI * (radius + distance);
        return spaceToLimit < 1 ? OUTSIDE : this.getIndex(turn);
    }

    //0 for the first ability, at the top, then 1 for the next one, clockwise
    private double getTurn(double x, double y) {return Math.atan2(x, -y) / (2 * Math.PI) * abilities.size();}
    private int getIndex(double turn) {return Math.floorMod(Math.round(turn), abilities.size());}

    private int getIconX(int index) {return (int) Math.round(Math.sin(2 * Math.PI * index / abilities.size()) * radius);}
    private int getIconY(int index) {return (int) Math.round(-Math.cos(2 * Math.PI * index / abilities.size()) * radius);}

    private PlayerAbility getChosenAbility() {return PlayerHelper.getChosenAbility(minecraft.player, abilities);}

    //the chosen one as long as the mouse stays in the middle
    private int getPointedIndex()
    {
        double x = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) - this.width / 2.0, y = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) - this.height / 2.0;
        return Math.hypot(x, y) < STILL_RADIUS ? abilities.indexOf(this.getChosenAbility()) : this.getIndex(this.getTurn(x, y));
    }

    // ----- choice -----

    private void choose()
    {
        int id = abilities.get(this.getPointedIndex()).id();
        if (id != this.getChosenAbility().id())
        {
            minecraft.player.setAttached(IncarnaAttachments.CHOSEN_ABILITY, id); //without waiting for the server
            ClientPlayNetworking.send(new AbilityChoiceC2SData(id));
            AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
        }
        this.onClose();
    }

    //the game must also know that the key is released
    @Override public boolean keyReleased(KeyEvent event)
    {
        if (IncarnaKeyBinds.ABILITY_KEY.matches(event)) {this.choose();}
        return false;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        if (IncarnaKeyBinds.ABILITY_KEY.matchesMouse(event)) {this.choose();}
        return false;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        this.choose();
        return true;
    }

    @Override public boolean isPauseScreen() {return false;}

    // ----- drawing -----

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        int pointedIndex = this.getPointedIndex();
        graphics.pose().pushMatrix();
        graphics.pose().translate(this.width / 2, this.height / 2);
        for (int i = 0; i < wheel.size(); i++)
        {
            if (i % 50 == 0) {graphics.nextStratum();} //the game compares each line with all the others of its stratum
            Line line = wheel.get(i);
            int color = line.part() == CENTER ? CENTER_COLOR : line.part() == pointedIndex ? POINTED_COLOR : PART_COLOR;
            graphics.fill(line.start(), line.y(), line.end(), line.y() + 1, color);
        }
        graphics.nextStratum();
        for (int i = 0; i < abilities.size(); i++) {this.drawAbility(graphics, i);}
        this.drawTexts(graphics, abilities.get(pointedIndex));
        graphics.pose().popMatrix();
        this.drawDescription(graphics, pointedIndex);
    }

    //the icons are smaller if there isn't enough room for all of them
    private void drawAbility(GuiGraphicsExtractor graphics, int index)
    {
        float scale = Math.min(1.0F, Mth.TWO_PI * radius / abilities.size() / 20);
        graphics.pose().pushMatrix();
        graphics.pose().translate(this.getIconX(index), this.getIconY(index));
        graphics.pose().scale(scale, scale);
        AbilityHud.drawIcon(graphics, abilities.get(index), -8, -8);
        graphics.pose().popMatrix();
    }

    //in the middle
    private void drawTexts(GuiGraphicsExtractor graphics, PlayerAbility ability)
    {
        PowerCooldown cooldown = ability.getCooldown(minecraft.player);
        Component state = cooldown.isOver() ? text("ready") : Component.literal(PowerTexts.formatSeconds(Mth.positiveCeilDiv(cooldown.left(), 20)));
        List<FormattedCharSequence> name = RowList.split(AbilityHud.getName(ability), 2 * radius - RING_WIDTH - 6, 3);
        int y = -(name.size() + 1) * 5;
        for (FormattedCharSequence line : name)
        {
            graphics.centeredText(this.font, line, 0, y, 0xFFFFFFFF);
            y += 10;
        }
        graphics.centeredText(this.font, state, 0, y + 1, cooldown.isOver() ? READY_COLOR : COOLDOWN_COLOR);
    }

    //next to the wheel, on the side of the icon
    private void drawDescription(GuiGraphicsExtractor graphics, int index)
    {
        int left = this.width / 2 - this.getDescriptionDistance(), right = this.width / 2 + this.getDescriptionDistance(), middle = this.height / 2 + this.getIconY(index);
        boolean isOnLeft = this.getIconX(index) < 0;
        graphics.setTooltipForNextFrame(this.font, descriptions.get(index), (screenWidth, screenHeight, x, y, width, height) ->
                new Vector2i(isOnLeft ? Math.max(4, left - width) : Math.min(right, screenWidth - width - 4), Math.max(4, Math.min(middle - height / 2, screenHeight - height - 4))), 0, 0, false);
    }

    private int getDescriptionDistance() {return radius + RING_WIDTH / 2 + 12;}
    private MutableComponent getDescription(PlayerAbility ability) {return ability.mutation() == null ? PowerTexts.getPowerDescription(ability.powers().getFirst().getName()) : new PowerTexts(ServerLoadedTree.TREE, 3).getDescription(ability.mutation());}

    //from start to end - 1
    private record Line(int part, int y, int start, int end) {}
}
