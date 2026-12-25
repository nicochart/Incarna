package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.SearchField;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.network.chat.Component;

import java.util.List;

//One of the lists that the whole tree shares : its mutations, or its composed powers
public abstract class EditorListScreen<T> extends EditorSubScreen
{
    protected static final int USE_COLOR = 0x7C8698;

    private final String name; //in the language files
    private RowList list;
    private String search = "";

    protected EditorListScreen(String name, MutationTreeScreen treeScreen)
    {
        super(text(name + ".title"), treeScreen, treeScreen);
        this.name = name;
    }

    protected abstract List<T> getElements();
    protected abstract String getSearchedText(T element);
    protected abstract RowList.Row createRow(T element);
    protected abstract void openNew();

    @Override protected Component getShortTitle() {return text(name);}
    @Override protected Component getHint() {return text(name + ".hint");}

    @Override protected void init()
    {
        this.addToolbar();

        int y = TOOLBAR_HEIGHT + 6, listWidth = this.width - this.getPanelWidth() - 12;
        SearchField searchField = this.addRenderableWidget(new SearchField(this.font, 6, y, listWidth, 16, text(name + ".search"), search, text ->
        {
            this.search = text;
            this.fillList();
        }).onEnter(() -> list.clickFirstRow()));
        this.setInitialFocus(searchField);
        double scrollAmount = list == null ? 0 : list.scrollAmount();
        this.list = this.addRenderableWidget(new RowList(6, y + 20, listWidth, this.height - y - 38));
        this.fillList();
        list.setScrollAmount(scrollAmount);

        int panelX = this.width - this.getPanelWidth() + 6, panelWidth = this.getPanelWidth() - 12;
        Component info = text(name + ".title").withStyle(ChatFormatting.BOLD).append(Component.literal("\n\n").append(text(name + ".info")).withStyle(style -> style.withBold(false).withColor(ChatFormatting.GRAY)));
        MultiLineTextWidget infoText = this.addRenderableWidget(new MultiLineTextWidget(panelX, y, info, this.font).setMaxWidth(panelWidth));
        this.addRenderableWidget(Button.builder(text(name + ".add"), button -> {searchField.setValue(""); this.openNew();}).bounds(panelX, y + infoText.getHeight() + 8, panelWidth, 20).build());
    }

    //the last one that has been created comes first
    private void fillList()
    {
        List<T> elements = this.getElements().reversed().stream().filter(element -> SearchField.matches(search, () -> this.getSearchedText(element))).toList();
        list.clear();
        elements.forEach(element -> list.addRow(this.createRow(element)));
        if (elements.isEmpty()) {list.addRow(new RowList.Row(text(this.getElements().isEmpty() ? name + ".empty" : "power.search.nothing").withStyle(ChatFormatting.GRAY), null));}
    }
}
