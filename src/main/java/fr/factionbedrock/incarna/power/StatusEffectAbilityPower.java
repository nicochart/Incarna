package fr.factionbedrock.incarna.power;

import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;

public class StatusEffectAbilityPower extends AbilityPower
{
    private final Function<Integer, MobEffectInstance> levelToEffectInstance;

    public StatusEffectAbilityPower(Item icon, Function<Integer, MobEffectInstance> levelToEffectInstance)
    {
        this(icon, levelToEffectInstance, (player) -> true);
    }

    public StatusEffectAbilityPower(Item icon, Function<Integer, MobEffectInstance> levelToEffectInstance, Function<ServerPlayer, Boolean> canTick)
    {
        super(icon, canTick);
        this.levelToEffectInstance = levelToEffectInstance;
    }

    @Override protected void tick(ServerPlayer player, int level)
    {
        player.addEffect(levelToEffectInstance.apply(level));
    }
}
