package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.event.ComposedPowerEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class BlockItemPlaceMixin
{
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void beforePlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir)
    {
        if (!ComposedPowerEvents.canPlaceBlock(context.getPlayer(), ((BlockItem) (Object) this).getBlock())) {cir.setReturnValue(InteractionResult.FAIL);}
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void afterPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir)
    {
        if (cir.getReturnValue().consumesAction()) {ComposedPowerEvents.onBlockPlaced(context.getPlayer(), ((BlockItem) (Object) this).getBlock());}
    }
}
