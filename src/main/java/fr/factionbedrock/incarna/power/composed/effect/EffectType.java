package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PartType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

//id : different for each effect of each power, so that two of them can add up
public abstract class EffectType extends PartType
{
    protected EffectType(PowerSetting<?> ... settings) {super(settings);}

    //when something happens, or every x seconds. info : InstantInfo.NOTHING if nothing in particular has happened
    public abstract void run(ServerPlayer player, PowerPart part, InstantInfo info, Identifier id);

    //true if it goes on as long as the conditions are met. Then start and stop are used, instead of run
    public boolean isLasting(PowerPart part) {return false;}
    public void start(ServerPlayer player, PowerPart part, Identifier id) {}
    public void keep(ServerPlayer player, PowerPart part, Identifier id) {} //every tick
    public void stop(ServerPlayer player, PowerPart part, Identifier id) {}
}
