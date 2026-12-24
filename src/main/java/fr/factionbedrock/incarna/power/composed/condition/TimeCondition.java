package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.server.level.ServerPlayer;

//The time of the overworld, in every dimension
public class TimeCondition extends ConditionType
{
    private static final int DAY = 24000;
    private static final int NIGHT_START = 12542, NIGHT_END = 23459; //when it is possible to sleep

    public static final ChoiceSetting PERIOD = new ChoiceSetting("period", "day", "night", "morning", "afternoon", "custom");
    public static final NumberSetting START = new NumberSetting("start", 0, 0, DAY - 1);
    public static final NumberSetting END = new NumberSetting("end", 6000, 0, DAY - 1);

    public TimeCondition() {super(TimeCondition::isRightTime, PERIOD, START, END);}

    private static boolean isRightTime(ServerPlayer player, PowerPart part)
    {
        int time = (int) Math.floorMod(player.level().getOverworldClockTime(), (long) DAY);
        boolean isNight = isBetween(time, NIGHT_START, NIGHT_END);
        return switch (part.get(PERIOD).getFirst())
        {
            case "night" -> isNight;
            case "morning" -> isBetween(time, 0, DAY / 4 - 1);
            case "afternoon" -> isBetween(time, DAY / 4, DAY / 2 - 1);
            case "custom" -> isBetween(time, START.getInt(part), END.getInt(part));
            default -> !isNight;
        };
    }

    //can go past midnight, or past dawn : from 22000 to 2000 for example
    private static boolean isBetween(int time, int start, int end) {return start <= end ? time >= start && time <= end : time >= start || time <= end;}

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power) {return setting == PERIOD || PERIOD.is(part, "custom");}
}
