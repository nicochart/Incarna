package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.client.gui.tree.EditorListScreen;
import fr.factionbedrock.incarna.client.gui.tree.MutationTreeScreen;
import fr.factionbedrock.incarna.client.gui.tree.RowList;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

//All the composed powers of the tree. A power does nothing until it is ticked in a mutation
public class PowerListScreen extends EditorListScreen<ComposedPower>
{
    public PowerListScreen(MutationTreeScreen treeScreen) {super("powers", treeScreen);}

    @Override protected List<ComposedPower> getElements() {return this.getTree().composedPowers();}
    @Override protected String getSearchedText(ComposedPower power) {return PowerTexts.getSearchedText(this.getTree(), power);}
    @Override protected void openNew() {this.open(new PowerScreen(treeScreen, this, 0));}

    @Override protected RowList.Row createRow(ComposedPower power)
    {
        PowerTexts texts = new PowerTexts(this.getTree(), 3);
        MutableComponent text = texts.getTitle(power);
        if (!power.name().isEmpty()) {text.append(Component.literal("\n").append(texts.getSentence(power)).withStyle(ChatFormatting.GRAY));}
        return new RowList.Row(text, () -> this.open(new PowerScreen(treeScreen, this, power.id()))).maxLines(4).footer(texts.getUse(power).withColor(USE_COLOR)).button("✘", text("powers.delete"), () -> this.delete(power));
    }

    private void delete(ComposedPower power)
    {
        treeScreen.deleteComposedPower(power.id());
        this.requestRefresh();
    }
}
