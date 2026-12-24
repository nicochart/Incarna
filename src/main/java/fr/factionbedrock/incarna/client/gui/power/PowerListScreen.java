package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.tree.MutationTreeScreen;
import fr.factionbedrock.incarna.client.gui.tree.RowList;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

//All the composed powers of the tree. A power does nothing until it is ticked in a mutation
public class PowerListScreen extends EditorSubScreen
{
    private static final int USE_COLOR = 0x7C8698;

    private RowList list;
    private String search = "";

    public PowerListScreen(MutationTreeScreen treeScreen)
    {
        super(text("powers.title"), treeScreen, treeScreen);
    }

    @Override protected void init()
    {
        this.addToolbar(text("powers.back"));

        int y = TOOLBAR_HEIGHT + 6, listWidth = this.width - PANEL_WIDTH - 12;
        SearchField searchField = this.addRenderableWidget(new SearchField(this.font, 6, y, listWidth, 16, text("powers.search"), search, text ->
        {
            this.search = text;
            this.fillList();
        }).onEnter(() -> list.clickFirstRow()));
        this.setInitialFocus(searchField);
        double scrollAmount = list == null ? 0 : list.scrollAmount();
        this.list = this.addRenderableWidget(new RowList(6, y + 20, listWidth, this.height - y - 38));
        this.fillList();
        list.setScrollAmount(scrollAmount);

        int panelX = this.width - PANEL_WIDTH + 6, panelWidth = PANEL_WIDTH - 12;
        Component info = text("powers.title").withStyle(ChatFormatting.BOLD).append(Component.literal("\n\n").append(text("powers.info")).withStyle(style -> style.withBold(false).withColor(ChatFormatting.GRAY)));
        MultiLineTextWidget infoText = this.addRenderableWidget(new MultiLineTextWidget(panelX, y, info, this.font).setMaxWidth(panelWidth));
        this.addRenderableWidget(Button.builder(text("powers.add"), button -> this.openPower(0)).bounds(panelX, y + infoText.getHeight() + 8, panelWidth, 20).build());
    }

    //the last one that has been composed comes first
    private void fillList()
    {
        List<ComposedPower> powers = this.getTree().composedPowers().reversed().stream().filter(power -> SearchField.matches(search, PowerTexts.getSearchedText(this.getTree(), power))).toList();
        list.clear();
        powers.forEach(power -> list.addRow(this.createRow(power)));
        if (powers.isEmpty()) {list.addRow(new RowList.Row(text(this.getTree().composedPowers().isEmpty() ? "powers.empty" : "power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }

    private RowList.Row createRow(ComposedPower power)
    {
        PowerTexts texts = new PowerTexts(this.getTree(), 3);
        MutableComponent text = texts.getTitle(power);
        if (!power.name().isEmpty() || !power.text().isEmpty()) {text.append(Component.literal("\n").append(texts.getSentence(power)).withStyle(ChatFormatting.GRAY));}
        return new RowList.Row(text, () -> this.openPower(power.id())).maxLines(4).footer(texts.getUse(power).withColor(USE_COLOR)).button("✘", text("powers.delete"), () -> this.deletePower(power.id()));
    }

    //id : 0 for a new one
    private void openPower(int id) {this.minecraft.gui.setScreen(new PowerScreen(treeScreen, this, id));}

    private void deletePower(int id)
    {
        treeScreen.deleteComposedPower(id);
        this.requestRefresh();
    }

    @Override protected void onTreeReplaced() {this.requestRefresh();}
    @Override protected Component getHint() {return text("powers.hint");}
}
