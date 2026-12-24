package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
public class ItemConsumeMixin
{
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void onConsume(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir)
    {
        if (user instanceof ServerPlayer player) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.EAT, InstantInfo.ofItem(stack));}
    }
}
