package fr.factionbedrock.incarna.power.composed;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.power.composed.effect.EffectType;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.TextSetting;
import fr.factionbedrock.incarna.registry.IncarnaPowerConditions;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

//"When ... -> ...", written in the game by the creator of the tree. Never modified, like MutationTree.
//name : can be empty, the sentence is then shown instead
//lines : one of them is enough (or), but everything in it must be true (and). No line means always
//outcomes : one of them is drawn, with its chances
//repeat : in seconds, for what lasts. 0 means only once, when the conditions become true
//cooldown : in seconds, for what happens at a precise moment
//text : what the players read. If it is empty, they read the sentence itself
public record ComposedPower(int id, String name, List<List<PowerPart>> lines, List<PowerOutcome> outcomes, double repeat, double cooldown, String text)
{
    public static final NumberSetting REPEAT = new NumberSetting("repeat", 0, 0, 86400, 2);
    public static final NumberSetting COOLDOWN = new NumberSetting("cooldown", 0, 0, 86400, 2);
    public static final TextSetting TEXT = new TextSetting("text", 300);
    private static final double DEFAULT_REPEAT = 60;

    public static final Codec<ComposedPower> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(ComposedPower::id),
            Codec.STRING.optionalFieldOf("name", "").forGetter(ComposedPower::name),
            PowerPart.codec(ComposedPower::getConditionOrInstant).listOf().listOf().optionalFieldOf("when", List.of()).forGetter(ComposedPower::lines),
            PowerOutcome.CODEC.listOf().fieldOf("then").forGetter(ComposedPower::outcomes),
            Codec.DOUBLE.xmap(REPEAT::clean, repeat -> repeat).optionalFieldOf("repeat", REPEAT.getDefaultValue()).forGetter(ComposedPower::repeat),
            Codec.DOUBLE.xmap(COOLDOWN::clean, cooldown -> cooldown).optionalFieldOf("cooldown", COOLDOWN.getDefaultValue()).forGetter(ComposedPower::cooldown),
            Codec.STRING.xmap(TEXT::clean, text -> text).optionalFieldOf("text", TEXT.getDefaultValue()).forGetter(ComposedPower::text)
    ).apply(instance, ComposedPower::new));

    //a power that can't be read (one of its parts doesn't exist anymore) is left out, the rest of the tree must not be lost with it
    public static final Codec<List<ComposedPower>> LIST_CODEC = Codec.either(CODEC, Codec.PASSTHROUGH).listOf().xmap(
            powers -> powers.stream().flatMap(power -> power.right().map(data -> {Incarna.LOGGER.error("Unknown composed power, left out : {}", data.getValue()); return Stream.<ComposedPower>empty();}).orElseGet(() -> power.left().stream())).toList(),
            powers -> powers.stream().map(Either::<ComposedPower, com.mojang.serialization.Dynamic<?>>left).toList());

    //there is always an outcome, even if it is still empty
    public ComposedPower
    {
        lines = lines.stream().filter(line -> !line.isEmpty()).toList();
        outcomes = outcomes.isEmpty() ? List.of(new PowerOutcome(PowerOutcome.CHANCE.getDefaultValue(), List.of())) : outcomes;
    }

    public static ComposedPower create(int id) {return new ComposedPower(id, "", List.of(), List.of(), 0, 0, "");}

    @Nullable private static PartType getConditionOrInstant(String name)
    {
        PartType condition = IncarnaPowerConditions.CONDITION_NAMES.get(name);
        return condition != null ? condition : IncarnaPowerInstants.INSTANT_NAMES.get(name);
    }

    public ComposedPower withName(String name) {return new ComposedPower(id, name.strip(), lines, outcomes, repeat, cooldown, text);}
    public ComposedPower withLines(List<List<PowerPart>> lines) {return new ComposedPower(id, name, lines, outcomes, repeat, cooldown, text);}
    public ComposedPower withOutcomes(List<PowerOutcome> outcomes) {return new ComposedPower(id, name, lines, outcomes, repeat, cooldown, text);}
    public ComposedPower withRepeat(double repeat) {return new ComposedPower(id, name, lines, outcomes, REPEAT.clean(repeat), cooldown, text);}
    public ComposedPower withCooldown(double cooldown) {return new ComposedPower(id, name, lines, outcomes, repeat, COOLDOWN.clean(cooldown), text);}
    public ComposedPower withText(String text) {return new ComposedPower(id, name, lines, outcomes, repeat, cooldown, TEXT.clean(text));}

    @Nullable public static PowerPart getInstant(List<PowerPart> line)
    {
        for (PowerPart part : line)
        {
            if (part.type() instanceof InstantType) {return part;}
        }
        return null;
    }

    public boolean isAlways() {return lines.isEmpty();}
    public boolean hasState() {return this.isAlways() || lines.stream().anyMatch(line -> getInstant(line) == null);}
    public boolean hasInstant() {return !this.getInstants().isEmpty();}
    public boolean hasInstant(InstantType type) {return this.getInstants().stream().anyMatch(instant -> instant.type() == type);}
    public List<PowerPart> getInstants() {return lines.stream().flatMap(List::stream).filter(part -> part.type() instanceof InstantType).toList();}
    public List<PowerPart> getEffects() {return outcomes.stream().flatMap(outcome -> outcome.effects().stream()).toList();}

    //"cancel" is decided before the thing happens, so the whole power is
    public boolean cancels() {return outcomes.stream().anyMatch(PowerOutcome::cancels);}
    public boolean hasChances() {return outcomes.size() > 1 || outcomes.getFirst().chance() < 100;}
    public double getTotalChance() {return outcomes.stream().mapToDouble(PowerOutcome::chance).sum();}

    //a new outcome takes the chances that are left, or half of the ones of the last outcome
    public ComposedPower withNewOutcome(List<PowerPart> effects)
    {
        List<PowerOutcome> newOutcomes = new ArrayList<>(outcomes);
        double chance = PowerOutcome.CHANCE.clean(100 - this.getTotalChance());
        if (chance < 1)
        {
            PowerOutcome last = newOutcomes.removeLast();
            chance = PowerOutcome.CHANCE.clean(last.chance() / 2);
            newOutcomes.add(last.withChance(last.chance() - chance));
        }
        newOutcomes.add(new PowerOutcome(chance, effects));
        return this.withOutcomes(List.copyOf(newOutcomes));
    }

    //the other outcomes share what is left, if there isn't enough for them
    public ComposedPower withChance(int index, double chance)
    {
        List<PowerOutcome> newOutcomes = new ArrayList<>();
        double others = this.getTotalChance() - outcomes.get(index).chance(), left = 100 - chance;
        boolean isTooMuch = others > left + 0.001;
        for (int i = 0; i < outcomes.size(); i++)
        {
            PowerOutcome outcome = outcomes.get(i);
            if (i == index) {newOutcomes.add(outcome.withChance(chance)); continue;}
            PowerOutcome newOutcome = isTooMuch && others > 0 ? outcome.withChance(left * outcome.chance() / others) : outcome;
            others -= outcome.chance();
            left -= newOutcome.chance();
            newOutcomes.add(newOutcome);
        }
        return this.withOutcomes(List.copyOf(newOutcomes));
    }

    //true if something in the outcomes must be done again from time to time
    public boolean canRepeat() {return this.hasState() && (this.hasChances() || this.getEffects().stream().anyMatch(effect -> !((EffectType) effect.type()).isLasting(effect)));}

    //what is always true never becomes true again : it has to be repeated
    public double getRepeatDelay() {return !this.canRepeat() ? 0 : this.isAlways() && repeat == 0 ? DEFAULT_REPEAT : repeat;}

    public boolean isComplete()
    {
        return !this.getEffects().isEmpty() && Stream.concat(lines.stream().flatMap(List::stream), this.getEffects().stream()).allMatch(PowerPart::isComplete);
    }
}
