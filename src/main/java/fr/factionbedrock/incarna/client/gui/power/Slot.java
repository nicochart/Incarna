package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

//A place in the sentence of a power : a part, or the end of a line, where something can be added. After the last line, it is a new one
public record Slot(boolean isEffect, int line, int index)
{
    public static final Slot NOTHING = new Slot(false, -1, -1);

    //all the effects of a line, for their chances
    public static Slot ofOutcome(int line) {return new Slot(true, line, -1);}
    public boolean isOutcome() {return isEffect && index == -1;}

    private List<PowerPart> getLine(ComposedPower power)
    {
        if (isEffect) {return line < power.outcomes().size() ? power.outcomes().get(line).effects() : List.of();}
        return line < power.lines().size() ? power.lines().get(line) : List.of();
    }

    @Nullable public PowerPart getPart(ComposedPower power) {return line >= 0 && index >= 0 && index < this.getLine(power).size() ? this.getLine(power).get(index) : null;}

    //false if it is only a place for something new
    public boolean exists(ComposedPower power) {return this.isOutcome() ? line < power.outcomes().size() : this.getPart(power) != null;}

    //the instant of this line, if there is already one
    @Nullable public PowerPart getInstant(ComposedPower power) {return isEffect ? null : ComposedPower.getInstant(this.getLine(power));}

    //replaces what is there, or adds something
    public ComposedPower withPart(ComposedPower power, PowerPart part)
    {
        List<PowerPart> newLine = with(this.getLine(power), index, part);
        if (!isEffect) {return power.withLines(with(power.lines(), line, newLine));}
        return line < power.outcomes().size() ? power.withOutcomes(with(power.outcomes(), line, power.outcomes().get(line).withEffects(newLine))) : power.withNewOutcome(newLine);
    }

    //a line disappears with its last part
    public ComposedPower without(ComposedPower power)
    {
        List<PowerPart> newLine = this.isOutcome() ? List.of() : without(this.getLine(power), index);
        if (!isEffect) {return power.withLines(newLine.isEmpty() ? without(power.lines(), line) : with(power.lines(), line, newLine));}
        return power.withOutcomes(newLine.isEmpty() && power.outcomes().size() > 1 ? without(power.outcomes(), line) : with(power.outcomes(), line, power.outcomes().get(line).withEffects(newLine)));
    }

    private static <T> List<T> with(List<T> list, int index, T element)
    {
        List<T> newList = new ArrayList<>(list);
        if (index < newList.size()) {newList.set(index, element);}
        else {newList.add(element);}
        return List.copyOf(newList);
    }

    private static <T> List<T> without(List<T> list, int index)
    {
        List<T> newList = new ArrayList<>(list);
        newList.remove(index);
        return List.copyOf(newList);
    }
}
