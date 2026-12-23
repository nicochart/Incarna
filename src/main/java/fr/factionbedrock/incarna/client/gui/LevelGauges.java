package fr.factionbedrock.incarna.client.gui;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.tree.LevelSettings;
import fr.factionbedrock.incarna.tree.PlayerProgress;
import fr.factionbedrock.incarna.tree.ServerLoadedTree;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.stream.Stream;

//The two gauges that must be full to gain a level. They follow the player : nothing to update when their progress changes
public class LevelGauges implements Renderable
{
    private static final int TIME_COLOR = 0xFFE8B84B;
    private static final int ACTIONS_COLOR = 0xFF6CC56C;
    private static final int EMPTY_COLOR = 0xFF0C0D10;
    private static final int BAR_HEIGHT = 5;

    private final int x, y, width;
    private final boolean hasTexts; //the texts are in the tooltip if there is no room for them

    public LevelGauges(int x, int y, int width, boolean hasTexts)
    {
        this.x = x;
        this.y = y;
        this.width = width;
        this.hasTexts = hasTexts;
    }

    public int getHeight() {return hasTexts ? 37 : 2 * BAR_HEIGHT + 2;}

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        Minecraft minecraft = Minecraft.getInstance();
        PlayerProgress progress = PlayerHelper.getPlayerProgress(minecraft.player);
        LevelSettings levels = ServerLoadedTree.TREE.levels();
        int need = levels.getNeed(progress.getLevel());
        boolean isMaxLevel = progress.getLevel() >= levels.maxLevel();
        Component time = Component.literal(isMaxLevel ? "✔" : getDuration((int) progress.time()) + " / " + getDuration(need));
        Component actions = Component.literal(isMaxLevel ? "✔" : (int) progress.actions() + " / " + need);

        int barY = y;
        if (hasTexts) {barY = this.drawTexts(graphics, minecraft.font, "time", time, barY);}
        this.drawBar(graphics, barY, isMaxLevel ? 1.0F : progress.time() / need, TIME_COLOR);
        barY += BAR_HEIGHT + (hasTexts ? 5 : 2);
        if (hasTexts) {barY = this.drawTexts(graphics, minecraft.font, "actions", actions, barY);}
        this.drawBar(graphics, barY, isMaxLevel ? 1.0F : progress.actions() / need, ACTIONS_COLOR);

        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + this.getHeight()) {return;}
        Stream<Component> lines = Stream.of(text("time").append(" : ").append(time), text("actions").append(" : ").append(actions), text(isMaxLevel ? "max_level" : "tooltip").withStyle(ChatFormatting.GRAY));
        List<FormattedCharSequence> wrappedLines = lines.flatMap(line -> minecraft.font.split(line, 190).stream()).toList();
        graphics.setTooltipForNextFrame(wrappedLines, mouseX, Math.max(mouseY, 18)); //not above the top of the screen
    }

    private int drawTexts(GuiGraphicsExtractor graphics, Font font, String name, Component value, int textY)
    {
        graphics.text(font, text(name), x, textY, 0xFFFFFFFF, false);
        graphics.text(font, value, x + width - font.width(value), textY, 0xFFB4BCCB, false);
        return textY + 11;
    }

    private void drawBar(GuiGraphicsExtractor graphics, int barY, float part, int color)
    {
        graphics.fill(x, barY, x + width, barY + BAR_HEIGHT, EMPTY_COLOR);
        graphics.fill(x + 1, barY + 1, x + 1 + Math.round((width - 2) * Math.min(part, 1.0F)), barY + BAR_HEIGHT - 1, color);
    }

    private static MutableComponent text(String key) {return Component.translatable("gui." + Incarna.MOD_ID + ".level_gauges." + key);}

    //45 min, 2 h 20, 35 h
    public static String getDuration(int seconds)
    {
        int minutes = seconds / 60;
        if (minutes < 60) {return minutes + "\u00a0min";}
        if (minutes >= 600) {return Math.round(minutes / 60.0F) + "\u00a0h";}
        return minutes / 60 + "\u00a0h" + (minutes % 60 == 0 ? "" : String.format("\u00a0%02d", minutes % 60));
    }
}
