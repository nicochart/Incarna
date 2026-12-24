package fr.factionbedrock.incarna.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
public interface MobEffectInstanceAccessor
{
    //the weaker but longer one, that comes back at the end
    @Nullable @Accessor("hiddenEffect") MobEffectInstance incarna$getHiddenEffect();
}
