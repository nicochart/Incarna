package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.FormattedCharSequence;

import java.util.function.Consumer;

//A command for a power, written with the same help as in a command block
public class CommandScreen extends Screen
{
    private static final int MAX_WIDTH = 400;

    private final Screen parent;
    private final Consumer<String> onDone;
    private String command;
    private CommandSuggestions suggestions;
    private Button doneButton;

    public CommandScreen(Screen parent, String command, Consumer<String> onDone)
    {
        super(PowerScreen.text("power.command"));
        this.parent = parent;
        this.command = command;
        this.onDone = onDone;
    }

    private int getFieldWidth() {return Math.min(this.width - 20, MAX_WIDTH);}

    @Override protected void init()
    {
        int fieldWidth = this.getFieldWidth(), x = (this.width - fieldWidth) / 2;
        EditBox field = this.addRenderableWidget(new EditBox(this.font, x, 48, fieldWidth, 20, this.title));
        field.setMaxLength(IncarnaPowerEffects.COMMAND_TEXT.getMaxLength());
        field.setValue(command);

        this.suggestions = new CommandSuggestions(this.minecraft, this, field, this.font, true, true, 0, 7, false, Integer.MIN_VALUE);
        suggestions.setAllowSuggestions(true);
        suggestions.updateCommandInfo();
        field.setResponder(text ->
        {
            this.command = text;
            suggestions.updateCommandInfo();
        });

        this.doneButton = this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.confirm()).bounds(this.width / 2 - 102, this.height - 26, 100, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(this.width / 2 + 2, this.height - 26, 100, 20).build());
        this.setInitialFocus(field);
    }

    @Override protected void setInitialFocus() {}

    private void confirm()
    {
        this.onDone.accept(command);
        this.onClose();
    }

    @Override public void onClose() {this.minecraft.gui.setScreen(parent);}

    // ----- mouse and keyboard -----

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (suggestions.keyPressed(event) || super.keyPressed(event)) {return true;}
        if (event.isConfirmation() && !command.isBlank()) {this.confirm();}
        return event.isConfirmation();
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {return suggestions.mouseScrolled(scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);}
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {return suggestions.mouseClicked(event) || super.mouseClicked(event, doubleClick);}

    // ----- drawing -----

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        doneButton.active = !command.isBlank();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 9, 0xFFFFFFFF);
        int y = 24;
        for (FormattedCharSequence line : this.font.split(PowerScreen.text("power.command.info"), this.getFieldWidth()))
        {
            graphics.centeredText(this.font, line, this.width / 2, y, 0xFFA0A0A0);
            y += 10;
        }
        suggestions.extractRenderState(graphics, mouseX, mouseY);
    }
}
