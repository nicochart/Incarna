package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.function.BiPredicate;

//near a creature, or near an ally : filter says which ones
public class NearEntityCondition extends ConditionType
{
    public static final NumberSetting DISTANCE = new NumberSetting("distance", 10, 1, 32);

    public NearEntityCondition(Filter filter, PowerSetting<?> ... settings)
    {
        super(isNear(filter), settings);
    }

    @Override public int getDelay() {return 10;}

    private static BiPredicate<ServerPlayer, PowerPart> isNear(Filter filter)
    {
        return (player, part) -> !player.level().getEntities(player, player.getBoundingBox().inflate(part.get(DISTANCE)), entity ->
                entity.isAlive() && !entity.isSpectator() && entity.distanceTo(player) <= part.get(DISTANCE) && filter.test(player, entity, part)).isEmpty();
    }

    @FunctionalInterface
    public interface Filter {boolean test(ServerPlayer player, Entity entity, PowerPart part);}
}
