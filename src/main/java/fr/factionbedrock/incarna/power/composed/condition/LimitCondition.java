package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.ToDoubleFunction;

//at most, or at least a number : health, hunger, air, altitude...
public class LimitCondition extends ConditionType
{
    public static final ChoiceSetting LIMIT = new ChoiceSetting("limit", "max", "min");

    private final NumberSetting number;

    public LimitCondition(ToDoubleFunction<ServerPlayer> value, NumberSetting number)
    {
        super((player, part) -> LIMIT.is(part, "max") ? value.applyAsDouble(player) <= part.get(number) : value.applyAsDouble(player) >= part.get(number), LIMIT, number);
        this.number = number;
    }

    public NumberSetting getNumber() {return number;}
}
