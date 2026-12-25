package fr.factionbedrock.incarna.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;

//A text field that shows its name as long as nothing is typed
public class SearchField extends EditBox
{
    @Nullable private Runnable onEnter;

    public SearchField(Font font, int x, int y, int width, int height, Component name, String search, Consumer<String> onSearch)
    {
        super(font, x, y, width, height, name);
        boolean isTooLong = font.width(name) > width - 10;
        String shownName = isTooLong ? font.plainSubstrByWidth(name.getString(), width - 10 - font.width("…")).strip() + "…" : name.getString();
        this.setValue(search);
        this.setSuggestion(search.isEmpty() ? shownName : null);
        this.setResponder(text ->
        {
            this.setSuggestion(text.isEmpty() ? shownName : null);
            onSearch.accept(text);
        });
    }

    //usually chooses the first thing found
    public SearchField onEnter(Runnable onEnter) {this.onEnter = onEnter; return this;}

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (onEnter == null || !event.isConfirmation() || this.getValue().isBlank()) {return super.keyPressed(event);}
        onEnter.run();
        return true;
    }

    //"Épée" is found with "epee"
    public static String simplify(String text) {return StringUtils.stripAccents(text).toLowerCase(Locale.ROOT).strip();}

    //each word of the search must be somewhere in the text
    public static boolean matches(String search, String text) {return Arrays.stream(simplify(search).split(" ")).allMatch(simplify(text)::contains);}
}
