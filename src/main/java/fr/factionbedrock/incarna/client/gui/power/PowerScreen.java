package fr.factionbedrock.incarna.client.gui.power;

import com.mojang.blaze3d.platform.InputConstants;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.tree.EditorSubScreen;
import fr.factionbedrock.incarna.client.gui.tree.MutationTreeScreen;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantType;
import fr.factionbedrock.incarna.power.composed.PartType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.effect.AttributeEffect;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import fr.factionbedrock.incarna.power.composed.setting.TextSetting;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

//Composition of a power : its sentence, and the settings of the selected word on the right
public class PowerScreen extends EditorSubScreen
{
    private static final int DEFAULT_ABILITY_COOLDOWN = 30; //in seconds

    private final SentenceArea sentence;
    private int powerId; //0 for a new power, until something is added to it
    private Slot selection;
    private PowerPanel panel;
    private boolean focusField;

    public PowerScreen(MutationTreeScreen treeScreen, Screen previousScreen, int powerId)
    {
        super(text("power.title"), treeScreen, previousScreen);
        this.powerId = powerId;
        this.selection = powerId == 0 ? new Slot(false, 0, 0) : Slot.NOTHING;
        this.focusField = powerId == 0; //a new power begins with a search
        this.sentence = new SentenceArea(this);
        ClientPlayNetworking.send(new IncarnaData("list_functions"));
        this.requestRefresh();
    }

    public ComposedPower getPower()
    {
        ComposedPower power = this.getTree().getComposedPower(powerId);
        return power == null ? ComposedPower.create(this.getTree().nextId()) : power;
    }

    public Slot getSelection() {return selection;}
    @Override protected boolean exists() {return powerId == 0 || this.getTree().getComposedPower(powerId) != null;}

    // ----- widgets -----

    @Override protected void init()
    {
        this.addToolbar();
        int nameX = redoButton.getRight() + 4;
        SearchField nameField = this.addRenderableWidget(new SearchField(this.font, nameX, 2, Math.min(saveButton.getX() - 4 - nameX, 200), 20, text("power.name"), this.getPower().name(), name -> this.changePower(power -> power.withName(name), "power.name")));
        nameField.setTooltip(Tooltip.create(text("power.name.tooltip")));
        nameField.moveCursorToStart(false);

        sentence.setRectangle(this.width - this.getPanelWidth(), this.height - TOOLBAR_HEIGHT - 14, 0, TOOLBAR_HEIGHT);
        sentence.setPower(this.getPower());
        this.addRenderableWidget(sentence);
        this.panel = new PowerPanel(this, panel, this.width - this.getPanelWidth() + 6, TOOLBAR_HEIGHT + 6, this.getPanelWidth() - 12, this.height - 4);
    }

    @Override protected void refresh()
    {
        super.refresh();
        if (focusField && panel.getFirstField() != null) {this.focusText(panel.getFirstField());}
        this.focusField = false;
    }

    // ----- selection -----

    public void select(Slot slot)
    {
        treeScreen.endAction();
        this.selection = slot;
        this.panel = null; //the next list begins at the top, without any search
        this.focusField = slot.isOutcome() || !slot.exists(this.getPower()) && slot != Slot.NOTHING; //the chances, or the search field
        this.requestRefresh();
    }

    //something new often needs a choice at once : a biome, an item... If it is cancelled, nothing is added
    public void addPart(PartType type)
    {
        PowerPart part = type.create();
        PowerSetting<?> choice = type.getSettings().stream().filter(setting -> !part.isFilled(setting)).findFirst().orElse(null);
        if (!hasPicker(choice)) {this.addPart(part); return;}
        this.focusField = true; //the search, when coming back to the list
        this.requestRefresh();
        this.openPicker(part, choice, this::addPart);
    }

    private void addPart(PowerPart part)
    {
        Slot slot = selection;
        boolean isFirstAbility = part.type() == IncarnaPowerInstants.ABILITY && !this.getPower().hasInstant() && this.getPower().cooldown() == 0;
        this.changePower(power -> isFirstAbility ? slot.withPart(power, part).withCooldown(DEFAULT_ABILITY_COOLDOWN) : slot.withPart(power, part), "");
        this.select(slot);
        this.focusField = true;
    }

    public void deleteSelection()
    {
        if (!selection.exists(this.getPower())) {return;}
        this.changePower(selection::without, "");
        this.select(Slot.NOTHING);
    }

    // ----- changes -----

    //action : empty if it is undone alone, otherwise the same action several times in a row is undone at once (typing a number)
    public void changePower(UnaryOperator<ComposedPower> change, String action)
    {
        ComposedPower newPower = change.apply(this.getPower());
        if (newPower.equals(this.getPower())) {return;}
        treeScreen.changeComposedPower(newPower, action);
        this.powerId = newPower.id();
        sentence.setPower(newPower);
    }

    public void changePart(UnaryOperator<PowerPart> change, String action)
    {
        Slot slot = selection;
        this.changePower(power -> slot.withPart(power, change.apply(slot.getPart(power))), action);
    }

    public void deletePower()
    {
        treeScreen.deleteComposedPower(powerId);
        this.onClose();
    }

    private static boolean hasPicker(@Nullable PowerSetting<?> setting) {return setting instanceof RegistrySetting<?> || setting instanceof TextSetting;}

    public void openPicker(PowerSetting<?> setting) {this.openPicker(selection.getPart(this.getPower()), setting, newPart -> this.changePart(part -> newPart, ""));}

    private void openPicker(PowerPart part, PowerSetting<?> setting, Consumer<PowerPart> onChoice)
    {
        if (setting instanceof RegistrySetting<?> things) {this.minecraft.gui.setScreen(new ValuePickerScreen(this, part.type(), things, part.get(things), values -> onChoice.accept(withValues(part, things, values))));}
        if (setting instanceof TextSetting command) {this.minecraft.gui.setScreen(new CommandScreen(this, part.get(command), text -> onChoice.accept(part.with(command, text))));}
    }

    //"+20 %" doesn't change an attribute that is worth 0
    private static PowerPart withValues(PowerPart part, RegistrySetting<?> setting, List<TagOrElementLocation> values)
    {
        PowerPart newPart = part.with(setting, values);
        boolean isUseless = setting == AttributeEffect.ATTRIBUTE && part.get(AttributeEffect.AMOUNT).equals(AttributeEffect.AMOUNT.getDefaultValue()) && PowerPanel.getAttributeValue(newPart, false) == 0;
        return isUseless ? newPart.with(AttributeEffect.OPERATION, List.of("add")).with(AttributeEffect.AMOUNT, 1.0) : newPart;
    }

    @Override protected void onTreeReplaced()
    {
        super.onTreeReplaced();
        if (this.exists()) {this.select(selection.exists(this.getPower()) ? selection : Slot.NOTHING);}
    }

    // ----- keyboard -----

    @Override public boolean keyPressed(KeyEvent event)
    {
        if (super.keyPressed(event)) {return true;}
        if (this.getFocused() instanceof EditBox || event.key() != InputConstants.KEY_DELETE) {return false;}
        this.deleteSelection();
        return true;
    }

    // ----- texts -----

    @Override protected Component getHint()
    {
        ComposedPower power = this.getPower();
        if (power.getEffects().isEmpty()) {return text(power.isAlways() ? "power.hint.new" : "power.hint.no_effect");}
        return text(power.isComplete() ? "power.hint" : "power.hint.incomplete");
    }

    //an instant can be combined with conditions, but not with another instant. Null if the part can be added
    @Nullable public Component getObstacle(PartType type)
    {
        if (type instanceof InstantType && selection.getInstant(this.getPower()) != null) {return text("power.obstacle.two_instants");}
        boolean canCancel = this.getPower().getInstants().stream().anyMatch(instant -> ((InstantType) instant.type()).isCancellable());
        return type == IncarnaPowerEffects.CANCEL && !canCancel ? text("power.obstacle.cancel") : null;
    }
}
