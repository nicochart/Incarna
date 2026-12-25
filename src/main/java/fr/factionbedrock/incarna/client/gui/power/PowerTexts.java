package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.client.gui.tree.TreeCanvas;
import fr.factionbedrock.incarna.power.composed.*;
import fr.factionbedrock.incarna.power.composed.condition.TimeCondition;
import fr.factionbedrock.incarna.power.composed.effect.AttributeEffect;
import fr.factionbedrock.incarna.power.composed.effect.StatusEffect;
import fr.factionbedrock.incarna.power.composed.effect.TargetedEffect;
import fr.factionbedrock.incarna.power.composed.setting.*;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import fr.factionbedrock.incarna.tree.Mutation;
import fr.factionbedrock.incarna.tree.MutationTree;
import fr.factionbedrock.incarna.tree.TreeNode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

//The sentences of the composed powers : "when I am in the water and it is night -> speed +20 %".
//Each part has its own ones in the language files. Their keys contain its choices : "composed_power.incarna.condition.health.text.max.not"
public class PowerTexts
{
    public static final int POWER_COLOR = 0xB9D3F5;
    private static final int VALUE_COLOR = 0xFFFFFF;

    private final MutationTree tree;
    private final int maxNames;

    //maxNames : a long list is cut after them
    public PowerTexts(MutationTree tree, int maxNames)
    {
        this.tree = tree;
        this.maxNames = maxNames;
    }

    public static MutableComponent getName(PartType type) {return Component.translatable(getKey(type));}

    @Nullable public static Component getTooltip(PartType type)
    {
        String key = getKey(type) + ".tooltip";
        return Language.getInstance().has(key) ? Component.translatable(key) : null;
    }

    //"night" also finds the time of day
    public static String getSearchedWords(PartType type) {return SearchField.simplify(getName(type).getString() + " " + Language.getInstance().getOrDefault(getKey(type) + ".search", ""));}

    private static String getKey(PartType type)
    {
        String kind = type instanceof ConditionType ? "condition" : type instanceof InstantType ? "instant" : "effect";
        return "composed_power." + Incarna.MOD_ID + "." + kind + "." + type.getName();
    }

    // ----- sentences -----

    public MutableComponent getSentence(ComposedPower power) {return Component.empty().append(this.getWhen(power)).append(" → ").append(this.getThen(power));}

    //in a list : its name if it has one, then its sentence. ⚠ : something must still be chosen
    public MutableComponent getTitle(ComposedPower power)
    {
        MutableComponent title = Component.literal(power.isComplete() ? "" : "⚠ ").withStyle(ChatFormatting.YELLOW), sentence = this.getSentence(power);
        if (power.name().isEmpty()) {return title.append(sentence.withColor(POWER_COLOR));}
        return title.append(Component.literal(power.name()).withColor(POWER_COLOR)).append(Component.literal("\n").append(sentence).withStyle(ChatFormatting.GRAY));
    }

    //the mutations where it is ticked
    public MutableComponent getUse(ComposedPower power)
    {
        List<Component> names = tree.getMutationsWith(power).stream().<Component>map(mutation -> Component.literal(mutation.name())).toList();
        return names.isEmpty() ? PowerScreen.text("powers.not_used") : PowerScreen.text("powers.used_in", this.joinNames(names, "and"));
    }

    //everything a search can find
    public static String getSearchedText(MutationTree tree, ComposedPower power)
    {
        String mutations = tree.getMutationsWith(power).stream().map(Mutation::name).collect(Collectors.joining(" "));
        return String.join(" ", power.name(), new PowerTexts(tree, 100).getSentence(power).getString(), mutations);
    }

    // ----- mutations -----

    //the powers that aren't composed in the game
    public static MutableComponent getPowerName(String power) {return Component.translatable("power." + Incarna.MOD_ID + "." + power);}
    public static MutableComponent getPowerDescription(String power) {return Component.translatable("power." + Incarna.MOD_ID + "." + power + ".desc");}

    //what the players read : the text of the creator, or what its powers do
    public MutableComponent getDescription(Mutation mutation)
    {
        if (!mutation.text().isEmpty()) {return Component.literal(mutation.text());}

        MutableComponent text = Component.empty();
        for (String power : mutation.powers()) {addPower(text, mutation, getPowerName(power), getPowerDescription(power));}
        for (ComposedPower power : tree.getWorkingPowers(mutation)) {addPower(text, mutation, Component.literal(power.name()), this.getSentence(power));}
        return text.getSiblings().isEmpty() ? PowerScreen.text("mutation.no_power") : text;
    }

    //its name is useless if the mutation has the same one
    private static void addPower(MutableComponent text, Mutation mutation, Component name, Component description)
    {
        boolean isNameUseful = !name.getString().isEmpty() && !name.getString().equalsIgnoreCase(mutation.name());
        text.append(text.getSiblings().isEmpty() ? "" : "\n").append(isNameUseful ? name.copy().append(" – ") : Component.empty()).append(description);
    }

    //the groups where it is ticked
    public MutableComponent getUse(Mutation mutation)
    {
        List<Component> names = tree.getGroupsWith(mutation.id()).stream().<Component>map(group -> Component.literal(group.name())).toList();
        return names.isEmpty() ? PowerScreen.text("mutations.not_used") : PowerScreen.text("mutations.used_in", this.joinNames(names, "and"));
    }

    public static String getSearchedText(MutationTree tree, Mutation mutation)
    {
        String groups = tree.getGroupsWith(mutation.id()).stream().map(TreeNode::name).collect(Collectors.joining(" "));
        return String.join(" ", mutation.name(), new PowerTexts(tree, 100).getDescription(mutation).getString(), groups);
    }

    // ----- parts of a sentence -----

    public Component getWhen(ComposedPower power)
    {
        if (power.isAlways()) {return PowerScreen.text("power.always");}
        MutableComponent text = Component.empty();
        for (List<PowerPart> line : power.lines())
        {
            text.append(text.getSiblings().isEmpty() ? PowerScreen.text("power.when").append(" ") : Component.literal(", ").append(PowerScreen.text("power.or_when")).append(" "));
            text.append(this.join(line, power));
        }
        return text;
    }

    public Component getThen(ComposedPower power)
    {
        MutableComponent text = Component.empty();
        for (PowerOutcome outcome : power.outcomes())
        {
            if (!text.getSiblings().isEmpty()) {text.append(separator("or"));}
            if (power.hasChances()) {text.append(PowerScreen.text("power.percent", formatNumber(outcome.chance()))).append(" ");}
            text.append(outcome.effects().isEmpty() ? PowerScreen.text("power.nothing") : this.join(outcome.effects(), power));
        }
        if (power.getRepeatDelay() > 0) {text.append(" (").append(PowerScreen.text("power.every", formatSeconds(power.getRepeatDelay()))).append(")");}
        if (power.cooldown() > 0 && power.hasInstant()) {text.append(" (").append(PowerScreen.text("power.with_cooldown", formatSeconds(power.cooldown()))).append(")");}
        return text;
    }

    private Component join(List<PowerPart> parts, ComposedPower power)
    {
        MutableComponent text = Component.empty();
        for (PowerPart part : parts) {text.append(text.getSiblings().isEmpty() ? Component.empty() : separator("and")).append(this.getText(part, power));}
        return text;
    }

    private static Component separator(String word) {return Component.literal(" ").append(PowerScreen.text("power." + word)).append(" ");}

    public MutableComponent getText(PowerPart part, ComposedPower power)
    {
        StringBuilder key = new StringBuilder(getKey(part.type())).append(".text");
        List<Object> values = new ArrayList<>();
        for (PowerSetting<?> setting : part.type().getSettings())
        {
            boolean isUseful = part.type().isUseful(setting, part, power);
            if (setting instanceof ChoiceSetting choice && choice.isSingle())
            {
                if (isUseful) {key.append(".").append(part.get(choice).getFirst());}
                else if (choice == TargetedEffect.TARGET) {key.append(".me");}
                continue;
            }
            if (setting instanceof RegistrySetting<?> things && !things.isRequired() && part.get(things).isEmpty()) {key.append(".any_").append(setting.getName());}
            if (setting == StatusEffect.DURATION && isUseful) {key.append(".timed");}
            values.add(this.getValueText(part, setting));
        }
        return Component.translatable(key.append(part.inverted() ? ".not" : "").toString(), values.toArray());
    }

    // ----- values -----

    public Component getValueText(PowerPart part, PowerSetting<?> setting)
    {
        MutableComponent text = switch (setting)
        {
            case RegistrySetting<?> things -> this.joinNames(part.get(things).stream().map(value -> getNameInSentence(things, value)).toList(), part.inverted() ? "nor" : "or");
            case MutationSetting mutations -> this.joinNames(part.get(mutations).stream().map(this::getMutationName).toList(), part.inverted() ? "nor" : "or");
            case ChoiceSetting choice -> this.joinNames(part.get(choice).stream().map(option -> getOptionName(choice, option)).toList(), part.inverted() ? "nor" : "or");
            case NumberSetting number -> getNumberText(number, part.get(number)).copy();
            case TextSetting words -> Component.literal(part.get(words));
            default -> Component.empty();
        };
        return part.isFilled(setting) ? text.withColor(VALUE_COLOR) : Component.literal("…").withColor(TreeCanvas.CUT_COLOR);
    }

    //"A, B or C", and "A, B nor C" for something that must not be true
    private MutableComponent joinNames(List<Component> names, String lastSeparator)
    {
        MutableComponent text = Component.empty();
        int shownNames = names.size() <= maxNames + 1 ? names.size() : maxNames;
        for (int i = 0; i < shownNames; i++)
        {
            if (i > 0) {text.append(i == names.size() - 1 ? separator(lastSeparator) : Component.literal(", "));}
            text.append(names.get(i));
        }
        return shownNames == names.size() ? text : text.append("… (+" + (names.size() - shownNames) + ")");
    }

    //"the Nether" instead of "Nether", if the language needs it
    private static Component getNameInSentence(RegistrySetting<?> setting, TagOrElementLocation value)
    {
        String key = value.id().toLanguageKey("composed_power." + Incarna.MOD_ID + ".in_sentence");
        boolean isPlaceOrFluid = setting.getRegistry().equals(Registries.DIMENSION) || setting.getRegistry().equals(Registries.FLUID);
        return isPlaceOrFluid && !value.tag() && Language.getInstance().has(key) ? Component.translatable(key) : PowerValues.getName(setting.getRegistry(), value);
    }

    private Component getMutationName(int id)
    {
        Mutation mutation = tree.getMutation(id);
        return mutation == null ? Component.literal("?").withColor(TreeCanvas.CUT_COLOR) : Component.literal(mutation.name());
    }

    public static Component getOptionName(ChoiceSetting setting, String option) {return PowerScreen.text("power.choice." + setting.getName() + "." + option);}

    private static Component getNumberText(NumberSetting setting, double number)
    {
        if (setting == StatusEffect.AMPLIFIER) {return number == 0 ? Component.empty() : Component.literal(" ").append(getLevel((int) number));}
        if (setting == AttributeEffect.AMOUNT) {return Component.literal((number > 0 ? "+" : "") + formatNumber(number));}
        if (setting == TimeCondition.START || setting == TimeCondition.END) {return Component.literal(formatHour((int) number));}
        return Component.literal(setting == StatusEffect.DURATION || setting == IncarnaPowerEffects.SECONDS ? formatSeconds(number) : formatNumber(number));
    }

    //the players see "II" for the amplifier 1
    public static Component getLevel(int amplifier) {return amplifier < 10 ? Component.translatable("enchantment.level." + (amplifier + 1)) : Component.literal("" + (amplifier + 1));}

    // ----- numbers -----

    public static String formatNumber(double number)
    {
        String text = BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
        Locale locale = Locale.forLanguageTag(Minecraft.getInstance().getLanguageManager().getSelected().replace('_', '-'));
        return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? text.replace('.', ',') : text;
    }

    public static String formatSeconds(double seconds)
    {
        if (seconds < 60 || seconds % 1 != 0) {return formatNumber(seconds) + "\u00a0s";}
        return (int) seconds / 60 + "\u00a0min" + (seconds % 60 == 0 ? "" : "\u00a0" + (int) seconds % 60 + "\u00a0s");
    }

    //a day starts at 6:00
    public static String formatHour(int ticks) {return String.format("%d:%02d", (ticks / 1000 + 6) % 24, ticks % 1000 * 60 / 1000);}
}
