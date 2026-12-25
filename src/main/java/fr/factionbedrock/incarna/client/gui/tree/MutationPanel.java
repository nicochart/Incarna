package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.tree.Mutation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

//Right part of a MutationScreen : what the players see of the mutation
public class MutationPanel extends SidePanel<MutationScreen>
{
    private final EditBox nameField;

    public MutationPanel(MutationScreen screen, int x, int y, int width, int bottom)
    {
        super(screen, x, y, width, bottom);
        Mutation mutation = screen.getMutation();
        this.addText(MutationScreen.text("mutation").withStyle(ChatFormatting.BOLD));
        this.addText(new PowerTexts(screen.getTree(), 3).getUse(mutation).withStyle(ChatFormatting.GRAY));
        this.nameField = this.addNameAndIcon(mutation.name(), mutation.icon(),
                name -> screen.changeMutation(other -> other.withName(name), "name"),
                icon -> screen.changeMutation(other -> other.withIcon(icon), ""));

        screen.addRenderableWidget(CycleButton.booleanBuilder(getEffectName(true), getEffectName(false), mutation.isNegative())
                .withTooltip(isNegative -> Tooltip.create(MutationScreen.text(isNegative ? "mutation.effect.negative.tooltip" : "mutation.effect.positive.tooltip")))
                .create(x, this.y, width, 20, MutationScreen.text("mutation.effect"), (button, isNegative) -> screen.changeMutation(other -> other.withNegative(isNegative), "")));
        this.y += 25;

        this.addText(MutationScreen.text("mutation.text"));
        int textHeight = Math.min(80, bottom - 36 - this.y); //the number of letters is written under it
        MultiLineEditBox textField = screen.addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(this.y).setPlaceholder(MutationScreen.text("mutation.text.default")).build(font, width, textHeight, MutationScreen.text("mutation.text")));
        textField.setCharacterLimit(Mutation.MAX_TEXT_LENGTH);
        textField.setValue(mutation.text());
        textField.setScrollAmount(0);
        textField.setValueListener(text -> screen.changeMutation(other -> other.withText(text), "text"));
        this.addButton(MutationScreen.text("mutation.delete"), bottom - 20, screen::deleteMutation);
    }

    private static Component getEffectName(boolean isNegative) {return MutationScreen.text(isNegative ? "mutation.effect.negative" : "mutation.effect.positive").withColor(isNegative ? TreeCanvas.NEGATIVE_COLOR : TreeCanvas.POSITIVE_COLOR);}

    public EditBox getNameField() {return nameField;}
}
