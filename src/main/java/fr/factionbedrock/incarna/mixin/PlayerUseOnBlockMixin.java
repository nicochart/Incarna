package fr.factionbedrock.incarna.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

//A right click on a block always tries the block, then the item. Only what has really done something counts
@Mixin(ServerPlayerGameMode.class)
public class PlayerUseOnBlockMixin
{
    @Shadow @Final protected ServerPlayer player;

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult onUseBlockWithItem(BlockState state, ItemStack stack, Level level, Player user, InteractionHand hand, BlockHitResult hitResult, Operation<InteractionResult> original)
    {
        InteractionResult result = original.call(state, stack, level, user, hand, hitResult);
        if (result.consumesAction()) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.USE_BLOCK, InstantInfo.ofBlock(state));}
        return result;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;useWithoutItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult onUseBlock(BlockState state, Level level, Player user, BlockHitResult hitResult, Operation<InteractionResult> original)
    {
        InteractionResult result = original.call(state, level, user, hitResult);
        if (result.consumesAction()) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.USE_BLOCK, InstantInfo.ofBlock(state));}
        return result;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult onUseItemOnBlock(ItemStack stack, UseOnContext context, Operation<InteractionResult> original)
    {
        InstantInfo info = InstantInfo.ofItem(stack);
        InteractionResult result = original.call(stack, context);
        if (result.consumesAction()) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.USE_ITEM, info);}
        return result;
    }
}
