package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

//something that the player does, and that doesn't last
public class ActionEffect extends EffectType
{
    private final BiConsumer<ServerPlayer, PowerPart> action;

    public ActionEffect(BiConsumer<ServerPlayer, PowerPart> action, PowerSetting<?> ... settings)
    {
        super(settings);
        this.action = action;
    }

    @Override public void run(ServerPlayer player, PowerPart part, InstantInfo info, Identifier id) {action.accept(player, part);}
}
