package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.InstantType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.ArrayUtils;

//Something done to the player, or to the other creature : the one who attacks, or the one who is attacked
public class TargetedEffect extends EffectType
{
    public static final ChoiceSetting TARGET = new ChoiceSetting("target", "me", "other");

    private final Action action;

    public TargetedEffect(Action action, PowerSetting<?> ... settings)
    {
        super(ArrayUtils.add(settings, TARGET));
        this.action = action;
    }

    @Override public void run(ServerPlayer player, PowerPart part, InstantInfo info, Identifier id)
    {
        if (TARGET.is(part, "me")) {action.run(player, player, part);}
        else if (info.other() instanceof LivingEntity other && other.isAlive()) {action.run(player, other, part);}
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power)
    {
        return setting != TARGET || power.getInstants().stream().anyMatch(instant -> ((InstantType) instant.type()).hasOther());
    }

    @FunctionalInterface
    public interface Action {void run(ServerPlayer player, LivingEntity target, PowerPart part);}
}
