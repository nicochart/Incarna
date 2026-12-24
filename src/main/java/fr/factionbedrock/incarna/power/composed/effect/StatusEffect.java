package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.mixin.MobEffectInstanceAccessor;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

//Any effect of the game. While the conditions are met, it is given for less than a minute, again and again :
//the potions keep working as usual, and nothing is left behind if the game stops
public class StatusEffect extends TargetedEffect
{
    private static final int LENGTH = 899, RENEWAL = 600; //in ticks. Regeneration, poison and wither work every 50, 25 and 40 ticks : 600 doesn't disturb them
    private static final int DELAY_AFTER_REMOVAL = 200; //after a bucket of milk, or when the golden hearts are used up

    public static final RegistrySetting<MobEffect> EFFECT = new RegistrySetting<>("effect", Registries.MOB_EFFECT).single();
    public static final NumberSetting AMPLIFIER = new NumberSetting("amplifier", 0, 0, 255);
    public static final NumberSetting DURATION = new NumberSetting("duration", 10, 0.05, 86400, 2); //in seconds

    public StatusEffect() {super(StatusEffect::give, EFFECT, AMPLIFIER, DURATION);}

    private static void give(ServerPlayer player, LivingEntity target, PowerPart part)
    {
        EFFECT.getHolder(part, player.registryAccess()).ifPresent(effect ->
                target.addEffect(new MobEffectInstance(effect, effect.value().isInstantaneous() ? 1 : DURATION.getTicks(part), AMPLIFIER.getInt(part)), player));
    }

    //instant health or saturation can't last
    @Override public boolean isLasting(PowerPart part)
    {
        MobEffect effect = EFFECT.getId(part) == null ? null : BuiltInRegistries.MOB_EFFECT.getValue(EFFECT.getId(part));
        return effect == null || !effect.isInstantaneous();
    }

    @Override public void start(ServerPlayer player, PowerPart part, Identifier id)
    {
        EFFECT.getHolder(part, player.registryAccess()).ifPresent(effect ->
        {
            MobEffectInstance current = player.getEffect(effect);
            if (current == null || current.getAmplifier() < AMPLIFIER.getInt(part)) {player.addEffect(createInstance(effect, LENGTH, part));}
        });
    }

    @Override public void keep(ServerPlayer player, PowerPart part, Identifier id)
    {
        EFFECT.getHolder(part, player.registryAccess()).ifPresent(effect ->
        {
            MobEffectInstance current = player.getEffect(effect);
            if (current == null || current.getAmplifier() < AMPLIFIER.getInt(part))
            {
                if (player.tickCount % DELAY_AFTER_REMOVAL == 0) {this.start(player, part, id);}
            }
            else if (current.getAmplifier() == AMPLIFIER.getInt(part) && current.endsWithin(LENGTH - RENEWAL)) {player.addEffect(createInstance(effect, current.getDuration() + RENEWAL, part));}
        });
    }

    //a potion that was hidden by this effect comes back
    @Override public void stop(ServerPlayer player, PowerPart part, Identifier id)
    {
        EFFECT.getHolder(part, player.registryAccess()).ifPresent(effect ->
        {
            MobEffectInstance current = player.getEffect(effect);
            boolean comesFromPower = current != null && !current.isVisible() && current.getAmplifier() == AMPLIFIER.getInt(part) && current.endsWithin(LENGTH);
            if (!comesFromPower) {return;}

            MobEffectInstance hiddenEffect = ((MobEffectInstanceAccessor) current).incarna$getHiddenEffect();
            player.removeEffect(effect);
            if (hiddenEffect != null) {player.addEffect(hiddenEffect);}
        });
    }

    private static MobEffectInstance createInstance(Holder<MobEffect> effect, int duration, PowerPart part)
    {
        return new MobEffectInstance(effect, duration, AMPLIFIER.getInt(part), false, false, true);
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power)
    {
        return setting == DURATION ? power.hasInstant() && this.isLasting(part) : super.isUseful(setting, part, power);
    }
}
