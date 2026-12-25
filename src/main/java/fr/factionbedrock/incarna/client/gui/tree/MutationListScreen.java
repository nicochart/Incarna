package fr.factionbedrock.incarna.client.gui.tree;

import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.tree.Mutation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

//All the mutations of the tree. A mutation does nothing until it is ticked in a group
public class MutationListScreen extends EditorListScreen<Mutation>
{
    public MutationListScreen(MutationTreeScreen treeScreen) {super("mutations", treeScreen);}

    @Override protected List<Mutation> getElements() {return this.getTree().mutations();}
    @Override protected String getSearchedText(Mutation mutation) {return PowerTexts.getSearchedText(this.getTree(), mutation);}
    @Override protected void openNew() {this.open(new MutationScreen(treeScreen, this, 0));}

    @Override protected RowList.Row createRow(Mutation mutation)
    {
        PowerTexts texts = new PowerTexts(this.getTree(), 3);
        Component text = Component.literal(mutation.name()).append(Component.literal("\n").append(texts.getDescription(mutation)).withStyle(ChatFormatting.GRAY));
        return new RowList.Row(text, () -> this.open(new MutationScreen(treeScreen, this, mutation.id()))).icon(TreeCanvas.getIcon(mutation.icon()), TreeCanvas.getColor(mutation)).maxLines(4)
                .footer(texts.getUse(mutation).withColor(USE_COLOR)).button("✘", text("mutations.delete"), () -> this.delete(mutation));
    }

    private void delete(Mutation mutation)
    {
        treeScreen.deleteMutation(mutation.id());
        this.requestRefresh();
    }
}
