package fr.factionbedrock.incarna.power.composed;

import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiPredicate;

//something that is true or false at any time
public class ConditionType extends PartType
{
    private final BiPredicate<ServerPlayer, PowerPart> condition;

    public ConditionType(BiPredicate<ServerPlayer, PowerPart> condition, PowerSetting<?> ... settings)
    {
        super(settings);
        this.condition = condition;
    }

    public boolean test(ServerPlayer player, PowerPart part) {return condition.test(player, part) != part.inverted();}

    //in ticks. What takes time to find isn't searched every tick
    public int getDelay() {return 1;}
}
