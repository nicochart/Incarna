package fr.factionbedrock.incarna.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public class PlayerUseOnEntityMixin
{
    @WrapOperation(method = "handleInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;interactOn(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult onUseItemOnEntity(ServerPlayer player, Entity entity, InteractionHand hand, Vec3 location, Operation<InteractionResult> original)
    {
        InstantInfo info = InstantInfo.ofItem(player.getItemInHand(hand), entity);
        InteractionResult result = original.call(player, entity, hand, location);
        if (result.consumesAction()) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.USE_ITEM, info);}
        return result;
    }
}
