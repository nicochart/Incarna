package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

//The light that is really there, from 0 to 15 : 4 outside at night, because of the moon
public class LightCondition extends ConditionType
{
    private static final int BRIGHT = 8;

    public static final ChoiceSetting LEVEL = new ChoiceSetting("level", "bright", "dark", "custom");
    public static final NumberSetting MIN = new NumberSetting("min", 0, 0, 15);
    public static final NumberSetting MAX = new NumberSetting("max", 7, 0, 15);

    public LightCondition() {super(LightCondition::isRightLight, LEVEL, MIN, MAX);}

    private static boolean isRightLight(ServerPlayer player, PowerPart part)
    {
        int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
        return switch (part.get(LEVEL).getFirst())
        {
            case "dark" -> light < BRIGHT;
            case "custom" -> light >= MIN.getInt(part) && light <= MAX.getInt(part);
            default -> light >= BRIGHT;
        };
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power) {return setting == LEVEL || LEVEL.is(part, "custom");}
}
