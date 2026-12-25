package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.power.PowerScreen;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import fr.factionbedrock.incarna.tree.Mutation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.UnaryOperator;

//A mutation : the powers to tick, and what the players see of it on the right
public class MutationScreen extends EditorSubScreen
{
    private int mutationId; //0 for a new mutation, until something is changed
    private MutationPanel panel;
    private SearchField searchField;
    private RowList powerList;
    private String search = "";
    private boolean focusNameField;

    public MutationScreen(MutationTreeScreen treeScreen, Screen previousScreen, int mutationId)
    {
        super(text("mutation"), treeScreen, previousScreen);
        this.mutationId = mutationId;
        this.focusNameField = mutationId == 0; //a new mutation begins with its name
        this.requestRefresh();
    }

    public Mutation getMutation()
    {
        Mutation mutation = this.getTree().getMutation(mutationId);
        return mutation == null ? Mutation.create(this.getTree().nextId(), text("mutation.default_name").getString(), Incarna.id("experience_crystal")) : mutation;
    }

    @Override protected boolean exists() {return mutationId == 0 || this.getTree().getMutation(mutationId) != null;}
    @Override protected Component getShortTitle() {return Component.literal(this.getMutation().name());}
    @Override protected Component getHint() {return text("mutation.hint");}

    // ----- widgets -----

    @Override protected void init()
    {
        this.addToolbar();

        int y = TOOLBAR_HEIGHT + 6, listWidth = this.width - this.getPanelWidth() - 12;
        Component composeText = text("power.add");
        int buttonWidth = this.font.width(composeText) + 10;
        this.searchField = this.addRenderableWidget(new SearchField(this.font, 6, y, listWidth - buttonWidth - 2, 16, text("powers.search"), search, text ->
        {
            this.search = text;
            this.fillPowerList();
        }).onEnter(this::tickFirstPower));
        this.addRenderableWidget(Button.builder(composeText, button -> this.open(new PowerScreen(treeScreen, this, 0))).bounds(6 + listWidth - buttonWidth, y, buttonWidth, 16).tooltip(Tooltip.create(text("power.add.tooltip"))).build());
        this.powerList = this.addRenderableWidget(new RowList(6, y + 20, listWidth, this.height - y - 38));
        this.fillPowerList();
        this.panel = new MutationPanel(this, this.width - this.getPanelWidth() + 6, y, this.getPanelWidth() - 12, this.height - 4);
    }

    @Override protected void refresh()
    {
        super.refresh();
        if (focusNameField) {this.focusText(panel.getNameField());}
        this.focusNameField = false;
    }

    //the ticked ones first, then the composed ones, beginning with the last one
    private void fillPowerList()
    {
        Mutation mutation = this.getMutation();
        powerList.clear();
        for (boolean isTicked : new boolean[]{true, false})
        {
            for (ComposedPower power : this.getTree().composedPowers().reversed())
            {
                if (mutation.composedPowers().contains(power.id()) == isTicked && SearchField.matches(search, PowerTexts.getSearchedText(this.getTree(), power))) {powerList.addRow(this.createRow(power));}
            }
            for (String power : IncarnaPowers.POWER_NAMES.keySet())
            {
                if (mutation.powers().contains(power) == isTicked && SearchField.matches(search, SidePanel.getPowerName(power).getString() + " " + SidePanel.getPowerDescription(power).getString())) {powerList.addRow(this.createRow(power));}
            }
        }
        if (powerList.children().isEmpty()) {powerList.addRow(new RowList.Row(text("power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }

    private RowList.Row createRow(String power)
    {
        MutableComponent description = SidePanel.getPowerDescription(power).withStyle(ChatFormatting.GRAY);
        if (IncarnaPowers.hasRanks(power)) {description.append(". ").append(text("ranks.power"));}
        return new RowList.Row(SidePanel.getPowerName(power).append("\n").append(description), () -> this.changeMutation(mutation -> mutation.withPowers(SidePanel.toggle(mutation.powers(), power)), ""))
                .checkBox(() -> this.getMutation().powers().contains(power));
    }

    private RowList.Row createRow(ComposedPower power)
    {
        PowerTexts texts = new PowerTexts(this.getTree(), 3);
        MutableComponent text = texts.getTitle(power);
        if (!power.name().isEmpty()) {text.append(Component.literal("\n").append(texts.getSentence(power)).withStyle(ChatFormatting.GRAY));}
        return new RowList.Row(text, () -> this.changeMutation(mutation -> mutation.withComposedPowers(SidePanel.toggle(mutation.composedPowers(), power.id())), "")).maxLines(4)
                .checkBox(() -> this.getMutation().composedPowers().contains(power.id()))
                .button("✎", text("power.edit"), () -> this.open(new PowerScreen(treeScreen, this, power.id())));
    }

    private void tickFirstPower()
    {
        if (powerList.clickFirstRow()) {searchField.setValue("");}
    }

    // ----- changes -----

    //action : empty if it is undone alone, otherwise the same action several times in a row is undone at once (typing a name)
    public void changeMutation(UnaryOperator<Mutation> change, String action)
    {
        Mutation newMutation = change.apply(this.getMutation());
        if (newMutation.equals(this.getMutation())) {return;}
        treeScreen.changeMutation(newMutation, action);
        this.mutationId = newMutation.id();
    }

    public void deleteMutation()
    {
        treeScreen.deleteMutation(mutationId);
        this.onClose();
    }

    //something that was found has been ticked : another search can begin
    @Override public boolean mouseReleased(MouseButtonEvent event)
    {
        boolean isUsed = super.mouseReleased(event);
        if (this.getFocused() == powerList && !search.isEmpty()) {this.focusText(searchField);}
        return isUsed;
    }
}
