package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.effect.*;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import fr.factionbedrock.incarna.power.composed.setting.TextSetting;
import fr.factionbedrock.incarna.util.IncarnaHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;

//The effects of the composed powers : what they do
public class IncarnaPowerEffects
{
    public static final LinkedHashMap<String, EffectType> EFFECT_NAMES = new LinkedHashMap<>();

    public static final NumberSetting HEALTH = new NumberSetting("health", 2, 0.1, 1024, 1); //2 = one heart
    public static final NumberSetting SECONDS = new NumberSetting("seconds", 5, 0.05, 86400, 2);
    public static final RegistrySetting<DamageType> DAMAGE = new RegistrySetting<>("damage", Registries.DAMAGE_TYPE, "magic").single();
    public static final ChoiceSetting DIRECTION = new ChoiceSetting("direction", "look", "up", "back");
    public static final NumberSetting STRENGTH = new NumberSetting("strength", 1, 0.1, 10, 1);
    public static final RegistrySetting<SoundEvent> SOUND_EVENT = new RegistrySetting<>("sound", Registries.SOUND_EVENT).single();
    public static final NumberSetting VOLUME = new NumberSetting("volume", 1, 0.1, 10, 1);
    public static final NumberSetting PITCH = new NumberSetting("pitch", 1, 0.5, 2, 2);
    public static final RegistrySetting<CommandFunction<CommandSourceStack>> FUNCTION_ID = new RegistrySetting<>("function", ResourceKey.<CommandFunction<CommandSourceStack>>createRegistryKey(Identifier.withDefaultNamespace("function"))).single();
    public static final TextSetting COMMAND_TEXT = new TextSetting("command", 2000);

    //as long as the conditions are met
    public static final EffectType STATUS_EFFECT = register("lasting", "status_effect", new StatusEffect());
    public static final EffectType ATTRIBUTE = register("lasting", "attribute", new AttributeEffect());

    //what the player does, or suffers
    public static final EffectType CANCEL = register("action", "cancel", new ActionEffect((player, part) -> {})); //see PlayerComposedPowers.isPrevented
    public static final EffectType HEAL = register("action", "heal", new TargetedEffect((player, target, part) -> target.heal(HEALTH.getFloat(part)), HEALTH));
    public static final EffectType HURT = register("action", "hurt", new TargetedEffect(IncarnaPowerEffects::hurt, HEALTH, DAMAGE));
    public static final EffectType SET_ON_FIRE = register("action", "set_on_fire", new TargetedEffect((player, target, part) -> target.igniteForTicks(SECONDS.getTicks(part)), SECONDS));
    public static final EffectType THROW = register("action", "throw", new ThrowEffect());
    public static final EffectType TELEPORT = register("action", "teleport", new TeleportEffect());
    public static final EffectType PUSH = register("action", "push", new TargetedEffect(IncarnaPowerEffects::push, DIRECTION, STRENGTH));

    //what is seen and heard
    public static final EffectType PARTICLES = register("show", "particles", new ParticlesEffect());
    public static final EffectType SOUND = register("show", "sound", new ActionEffect((player, part) -> SOUND_EVENT.getHolder(part, player.registryAccess()).ifPresent(sound ->
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, VOLUME.getFloat(part), PITCH.getFloat(part))), SOUND_EVENT, VOLUME, PITCH));

    //everything else
    public static final EffectType FUNCTION = register("command", "function", new ActionEffect((player, part) -> IncarnaHelper.runFunction(player, FUNCTION_ID.getId(part)), FUNCTION_ID));
    public static final EffectType COMMAND = register("command", "command", new ActionEffect((player, part) -> IncarnaHelper.runCommand(player, part.get(COMMAND_TEXT)), COMMAND_TEXT));

    public static EffectType register(String category, String name, EffectType effect)
    {
        effect.setName(category, name);
        EFFECT_NAMES.put(name, effect);
        return effect;
    }

    private static void hurt(ServerPlayer player, LivingEntity target, PowerPart part)
    {
        DAMAGE.getHolder(part, player.registryAccess()).ifPresent(damage ->
                target.hurtServer(player.level(), target == player ? new DamageSource(damage) : new DamageSource(damage, player), HEALTH.getFloat(part)));
    }

    //the direction is always the one of the player
    private static void push(ServerPlayer player, LivingEntity target, PowerPart part)
    {
        Vec3 look = player.getLookAngle();
        Vec3 direction = switch (part.get(DIRECTION).getFirst())
        {
            case "up" -> new Vec3(0, 1, 0);
            case "back" -> look.reverse();
            default -> look;
        };
        target.addDeltaMovement(direction.scale(part.get(STRENGTH)));
        target.applyPostImpulseGraceTime(10); //otherwise the server could think that the player is cheating
        if (target instanceof ServerPlayer targetPlayer) {targetPlayer.connection.send(new ClientboundSetEntityMotionPacket(targetPlayer));}
        else {target.syncVelocity = true;}
    }
}
