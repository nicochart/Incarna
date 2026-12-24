package fr.factionbedrock.incarna.power.composed;

import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;

import java.util.function.BiPredicate;

//something that happens to the player at a precise moment
public class InstantType extends PartType
{
    private final BiPredicate<InstantInfo, PowerPart> filter;
    private boolean isCancellable = false;
    private boolean hasOther = false;
    private int attemptDelay = 0;
    private boolean isHeld = false;

    public InstantType(PowerSetting<?> ... settings) {this((info, part) -> true, settings);}

    public InstantType(BiPredicate<InstantInfo, PowerPart> filter, PowerSetting<?> ... settings)
    {
        super(settings);
        this.filter = filter;
    }

    //attemptDelay : in ticks. The game tries again and again while the player is burning, or while a button is held.
    //All of this is a single attempt, otherwise a "50%" would end up happening every time
    public InstantType cancellable(int attemptDelay)
    {
        this.isCancellable = true;
        this.attemptDelay = attemptDelay;
        return this;
    }

    //the attempt goes on until the button is released
    public InstantType held()
    {
        this.isHeld = true;
        return this;
    }

    //another creature is concerned
    public InstantType withOther()
    {
        this.hasOther = true;
        return this;
    }

    public boolean isCancellable() {return isCancellable;}
    public boolean hasOther() {return hasOther;}
    public int getAttemptDelay() {return attemptDelay;}
    public boolean isHeld() {return isHeld;}

    public boolean matches(PowerPart part, InstantInfo info) {return filter.test(info, part);}
}
