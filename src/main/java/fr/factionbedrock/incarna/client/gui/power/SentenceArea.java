package fr.factionbedrock.incarna.client.gui.power;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantType;
import fr.factionbedrock.incarna.power.composed.PowerOutcome;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

//The sentence of a power, made of words to click. Each line of conditions and each outcome has its own line
public class SentenceArea extends AbstractScrollArea
{
    private static final int MARGIN = 8, PADDING = 4, SPACE = 4, ROW_SPACE = 3, LINE_SPACE = 4;
    private static final int TEXT_COLOR = 0xFF97A1B3;
    private static final int CONDITION_COLOR = 0xFF2C4A73, INSTANT_COLOR = 0xFF6E4F1C, EFFECT_COLOR = 0xFF2F5F33, SETTINGS_COLOR = 0xFF363C49;

    private final PowerScreen screen;
    private final Font font;
    private final List<Word> words = new ArrayList<>();
    private int indent, wordX, wordY, rowHeight; //where the next word goes

    public SentenceArea(PowerScreen screen)
    {
        super(0, 0, 0, 0, screen.getTitle(), AbstractScrollArea.defaultSettings(16));
        this.screen = screen;
        this.font = Minecraft.getInstance().font;
    }

    // ----- words -----

    public void setPower(ComposedPower power)
    {
        PowerTexts texts = new PowerTexts(screen.getTree(), 2), fullTexts = new PowerTexts(screen.getTree(), 20);
        words.clear();
        this.wordY = MARGIN;
        this.rowHeight = 0;
        boolean hasEffects = !power.getEffects().isEmpty();
        int chanceX = MARGIN + font.width("→") + SPACE;
        int chanceWidth = hasEffects ? power.outcomes().stream().mapToInt(outcome -> font.width(getChance(outcome.chance()))).max().orElse(0) + 2 * PADDING : 0;
        this.indent = Math.max(MARGIN + font.width(PowerScreen.text(power.lines().size() > 1 ? "power.or_when" : "power.when")), chanceX + chanceWidth) + SPACE;

        if (power.isAlways())
        {
            this.startLine(PowerScreen.text("power.always"), MARGIN);
            this.addWord(PowerScreen.text("power.add_when"), new Slot(false, 0, 0), 0);
        }
        for (int i = 0; i < power.lines().size(); i++)
        {
            this.startLine(PowerScreen.text(i == 0 ? "power.when" : "power.or_when"), MARGIN);
            this.addParts(power, power.lines().get(i), false, i, texts, fullTexts);
        }
        if (!power.isAlways()) {this.addNewLineWord(new Slot(false, power.lines().size(), 0));}

        this.wordY += 2 * LINE_SPACE;
        for (int i = 0; i < power.outcomes().size(); i++)
        {
            PowerOutcome outcome = power.outcomes().get(i);
            this.startLine(Component.literal("→"), MARGIN);
            this.wordX = chanceX;
            if (hasEffects) {this.addWord(getChance(outcome.chance()), Slot.ofOutcome(i), SETTINGS_COLOR);}
            this.wordX = hasEffects ? indent : chanceX;
            this.addParts(power, outcome.effects(), true, i, texts, fullTexts);
        }
        double left = PowerOutcome.CHANCE.clean(100 - power.getTotalChance());
        if (hasEffects && left > 0)
        {
            this.startLine(getChance(left), chanceX + PADDING);
            this.addWord(PowerScreen.text("power.nothing"), null, 0);
        }
        if (hasEffects) {this.addNewLineWord(new Slot(true, power.outcomes().size(), 0));}

        this.wordY += 2 * LINE_SPACE;
        this.startLine(CommonComponents.EMPTY, MARGIN);
        this.wordX = MARGIN;
        this.addWord(getSettingsText(power), Slot.NOTHING, SETTINGS_COLOR);
        this.refreshScrollAmount();
        words.stream().filter(word -> screen.getSelection().equals(word.slot()) && word.slot() != Slot.NOTHING).findFirst().ifPresent(this::show);
    }

    //its beginning, if it is too high
    private void show(Word word)
    {
        double top = word.y() - MARGIN, bottom = word.y() + word.height() + MARGIN;
        this.setScrollAmount(Math.clamp(this.scrollAmount(), Math.min(top, bottom - this.height), top));
    }

    private void addParts(ComposedPower power, List<PowerPart> parts, boolean areEffects, int line, PowerTexts texts, PowerTexts fullTexts)
    {
        for (int i = 0; i < parts.size(); i++)
        {
            PowerPart part = parts.get(i);
            if (i > 0) {this.addWord(PowerScreen.text("power.and"), null, 0);}
            Component text = texts.getText(part, power), fullText = fullTexts.getText(part, power);
            this.addWord(text, new Slot(areEffects, line, i), areEffects ? EFFECT_COLOR : part.type() instanceof InstantType ? INSTANT_COLOR : CONDITION_COLOR);
            if (!text.getString().equals(fullText.getString())) {words.add(words.removeLast().withTooltip(fullText));}
        }
        this.addWord(PowerScreen.text(!parts.isEmpty() ? "power.add_and" : areEffects ? "power.add_effect" : "power.add_when"), new Slot(areEffects, line, parts.size()), 0);
    }

    private static Component getChance(double chance) {return PowerScreen.text("power.percent", PowerTexts.formatNumber(chance));}

    private static Component getSettingsText(ComposedPower power)
    {
        MutableComponent text = Component.empty().append(PowerScreen.text("power.settings"));
        if (power.canRepeat()) {text.append(" · ").append(power.getRepeatDelay() == 0 ? PowerScreen.text("power.once") : PowerScreen.text("power.every", PowerTexts.formatSeconds(power.getRepeatDelay())));}
        if (power.hasInstant()) {text.append(" · ").append(power.cooldown() == 0 ? PowerScreen.text("power.no_cooldown") : PowerScreen.text("power.with_cooldown", PowerTexts.formatSeconds(power.cooldown())));}
        return power.text().isEmpty() ? text : text.append(" · ").append(PowerScreen.text("power.with_text"));
    }

    private void startLine(Component text, int x)
    {
        if (!words.isEmpty()) {this.wordY += rowHeight + LINE_SPACE;}
        this.rowHeight = 0;
        this.wordX = x;
        this.addWord(text, null, 0);
        this.wordX = Math.max(wordX, indent);
    }

    private void addNewLineWord(Slot slot)
    {
        this.startLine(CommonComponents.EMPTY, MARGIN);
        this.wordX = MARGIN;
        this.addWord(PowerScreen.text("power.add_or"), slot, 0);
    }

    //slot : null if it can't be clicked. color : 0 for something that can be added
    private void addWord(Component text, @Nullable Slot slot, int color)
    {
        int padding = slot == null ? 0 : PADDING, right = this.width - MARGIN;
        List<FormattedCharSequence> lines = font.split(text, right - indent - 2 * padding);
        int wordWidth = lines.stream().mapToInt(font::width).max().orElse(0) + 2 * padding;
        if (wordX > indent && wordX + wordWidth > right)
        {
            this.wordX = indent;
            this.wordY += rowHeight + ROW_SPACE;
            this.rowHeight = 0;
        }
        words.add(new Word(lines, wordX, wordY, wordWidth, Math.max(1, lines.size()) * 10 + 4, slot, color, null));
        this.wordX += wordWidth + SPACE;
        this.rowHeight = Math.max(rowHeight, words.getLast().height());
    }

    @Override protected int contentHeight() {return wordY + rowHeight + MARGIN;}

    // ----- mouse -----

    @Nullable private Word getWordAt(double mouseX, double mouseY)
    {
        if (!this.isMouseOver(mouseX, mouseY) || this.isOverScrollbar(mouseX, mouseY) && this.scrollable()) {return null;}
        double x = mouseX - this.getX(), y = mouseY - this.getY() + this.scrollAmount();
        return words.stream().filter(word -> word.slot() != null && x >= word.x() && x < word.x() + word.width() && y >= word.y() && y < word.y() + word.height()).findFirst().orElse(null);
    }

    @Override public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        if (this.updateScrolling(event)) {return;}
        Word word = this.getWordAt(event.x(), event.y());
        if (word != null) {playButtonClickSound(Minecraft.getInstance().getSoundManager());}
        screen.select(word == null ? Slot.NOTHING : word.slot());
    }

    @Override public void playDownSound(SoundManager soundManager) {}

    // ----- drawing -----

    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        Word hoveredWord = this.getWordAt(mouseX, mouseY);
        graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
        words.forEach(word -> this.drawWord(graphics, word, word == hoveredWord));
        graphics.disableScissor();
        this.extractScrollbar(graphics, mouseX, mouseY);

        if (hoveredWord == null) {return;}
        graphics.requestCursor(CursorTypes.POINTING_HAND);
        if (hoveredWord.tooltip() != null) {graphics.setTooltipForNextFrame(font.split(hoveredWord.tooltip(), 220), mouseX, mouseY);}
    }

    private void drawWord(GuiGraphicsExtractor graphics, Word word, boolean isHovered)
    {
        int x = this.getX() + word.x(), y = this.getY() + word.y() - (int) this.scrollAmount();
        boolean isAddition = word.slot() != null && word.color() == 0, isSelected = word.slot() != null && word.slot().equals(screen.getSelection());
        if (word.slot() != null)
        {
            int color = isAddition ? 0xFF1B1E24 : word.color();
            graphics.fill(x, y, x + word.width(), y + word.height(), isHovered ? ARGB.srgbLerp(0.15F, color, 0xFFFFFFFF) : color);
            graphics.outline(x, y, word.width(), word.height(), isSelected ? 0xFFFFFFFF : isAddition ? 0xFF4A5160 : ARGB.srgbLerp(0.25F, word.color(), 0xFFFFFFFF));
        }
        int textX = x + (word.slot() == null ? 0 : PADDING), textY = y + 3;
        int textColor = word.slot() == null || isAddition ? TEXT_COLOR : ARGB.srgbLerp(0.72F, word.color(), 0xFFFFFFFF); //the values are white
        for (FormattedCharSequence line : word.lines())
        {
            graphics.text(font, line, textX, textY, isAddition && (isHovered || isSelected) ? 0xFFFFFFFF : textColor, false);
            textY += 10;
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {output.add(NarratedElementType.TITLE, new PowerTexts(screen.getTree(), 2).getSentence(screen.getPower()));}

    private record Word(List<FormattedCharSequence> lines, int x, int y, int width, int height, @Nullable Slot slot, int color, @Nullable Component tooltip)
    {
        public Word withTooltip(Component tooltip) {return new Word(lines, x, y, width, height, slot, color, tooltip);}
    }
}
