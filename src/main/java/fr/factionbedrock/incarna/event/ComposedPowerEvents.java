package fr.factionbedrock.incarna.event;

import fr.factionbedrock.incarna.power.composed.CancelledAction;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.InstantType;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaAttachments;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.BlockEvents;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

//Notices the instants of the composed powers. The rest of them is in the mixins (jump, land, eat...) and in PlayerHelper (ability)
public class ComposedPowerEvents
{
    public static void registerComposedPowerEvents()
    {
        registerFights();
        registerItems();
        registerBlocks();

        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> PlayerComposedPowers.happen(player, IncarnaPowerInstants.CHANGE_DIMENSION, InstantInfo.ofDimension(destination.dimension())));

        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> isPrevented(player, IncarnaPowerInstants.SLEEP, InstantInfo.NOTHING) ? Player.BedSleepingProblem.OTHER_PROBLEM : null);
        EntitySleepEvents.START_SLEEPING.register((entity, pos) ->
        {
            if (entity instanceof ServerPlayer player) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.SLEEP, InstantInfo.NOTHING);}
        });
    }

    private static void registerFights()
    {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
        {
            if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {return true;} //the void and /kill : nobody must be stuck

            ServerPlayer attacker = getAttacker(entity, source);
            boolean isPrevented = entity instanceof ServerPlayer player && PlayerComposedPowers.isPrevented(player, IncarnaPowerInstants.HURT, InstantInfo.ofDamage(source, source.getEntity()));
            return !isPrevented && (attacker == null || !PlayerComposedPowers.isPrevented(attacker, IncarnaPowerInstants.ATTACK, InstantInfo.ofDamage(source, entity)));
        });

        //not called when the entity dies
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, isBlocked) ->
        {
            if (damage <= 0) {return;}
            ServerPlayer attacker = getAttacker(entity, source);
            if (entity instanceof ServerPlayer player) {PlayerComposedPowers.happen(player, IncarnaPowerInstants.HURT, InstantInfo.ofDamage(source, source.getEntity()));}
            if (attacker != null) {PlayerComposedPowers.happen(attacker, IncarnaPowerInstants.ATTACK, InstantInfo.ofDamage(source, entity));}
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            ServerPlayer attacker = getAttacker(entity, source);
            if (attacker == null) {return;}
            PlayerComposedPowers.happen(attacker, IncarnaPowerInstants.ATTACK, InstantInfo.ofDamage(source, entity));
            PlayerComposedPowers.happen(attacker, IncarnaPowerInstants.KILL, InstantInfo.ofDamage(source, entity));
        });
    }

    //the armor hits back with thorns, not the player
    @Nullable private static ServerPlayer getAttacker(LivingEntity entity, DamageSource source)
    {
        return source.getEntity() instanceof ServerPlayer player && player != entity && !source.is(DamageTypes.THORNS) ? player : null;
    }

    private static void registerItems()
    {
        UseItemCallback.EVENT.register((player, level, hand) ->
        {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty() || player.isSpectator() || player.getCooldowns().isOnCooldown(stack)) {return InteractionResult.PASS;}

            InstantInfo info = InstantInfo.ofItem(stack);
            Consumable consumable = stack.get(DataComponents.CONSUMABLE);
            boolean canEat = consumable != null && consumable.canConsume(player, stack);
            if (!(player instanceof ServerPlayer serverPlayer))
            {
                return getClientResult(Stream.concat(getCancelledActions(player, IncarnaPowerInstants.USE_ITEM, info), canEat ? getCancelledActions(player, IncarnaPowerInstants.EAT, info) : Stream.empty()).toList());
            }

            boolean isUsePrevented = PlayerComposedPowers.isPrevented(serverPlayer, IncarnaPowerInstants.USE_ITEM, info);
            boolean isEatPrevented = canEat && PlayerComposedPowers.isPrevented(serverPlayer, IncarnaPowerInstants.EAT, info);
            if (isUsePrevented || isEatPrevented) {return InteractionResult.FAIL;}
            PlayerComposedPowers.happen(serverPlayer, IncarnaPowerInstants.USE_ITEM, info);
            return InteractionResult.PASS;
        });

        ItemEvents.USE_ON.register(context -> context.getPlayer() != null && isPrevented(context.getPlayer(), IncarnaPowerInstants.USE_ITEM, InstantInfo.ofItem(context.getItemInHand())) ? InteractionResult.FAIL : null);

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
        {
            InstantInfo info = InstantInfo.ofItem(player.getItemInHand(hand), entity);
            if (player.isSpectator()) {return InteractionResult.PASS;}
            if (!(player instanceof ServerPlayer)) {return getClientResult(getCancelledActions(player, IncarnaPowerInstants.USE_ITEM, info).toList());}
            return isPrevented(player, IncarnaPowerInstants.USE_ITEM, info) ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }

    //with a success, the server is asked but nothing begins on the client
    private static InteractionResult getClientResult(List<CancelledAction> actions)
    {
        if (actions.isEmpty()) {return InteractionResult.PASS;}
        return actions.stream().allMatch(CancelledAction::isCertain) ? InteractionResult.FAIL : InteractionResult.SUCCESS;
    }

    private static void registerBlocks()
    {
        //the block doesn't react, as if the player was crouching : the item in the hand can still be used
        BlockEvents.USE_ITEM_ON.register((stack, state, level, pos, player, hand, hitResult) -> isPrevented(player, IncarnaPowerInstants.USE_BLOCK, InstantInfo.ofBlock(state)) ? InteractionResult.PASS : null);

        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !isPrevented(player, IncarnaPowerInstants.BREAK_BLOCK, InstantInfo.ofBlock(state)));
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) ->
        {
            if (player instanceof ServerPlayer serverPlayer) {PlayerComposedPowers.happen(serverPlayer, IncarnaPowerInstants.BREAK_BLOCK, InstantInfo.ofBlock(state));}
        });

        //the client doesn't even begin to mine
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
        {
            boolean isImpossible = level.isClientSide() && getCancelledActions(player, IncarnaPowerInstants.BREAK_BLOCK, InstantInfo.ofBlock(level.getBlockState(pos))).anyMatch(CancelledAction::isCertain);
            return isImpossible ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }

    public static boolean canPlaceBlock(@Nullable Player player, Block block) {return player == null || !isPrevented(player, IncarnaPowerInstants.PLACE_BLOCK, InstantInfo.ofBlock(block.defaultBlockState()));}

    public static void onBlockPlaced(@Nullable Player player, Block block)
    {
        if (player instanceof ServerPlayer serverPlayer) {PlayerComposedPowers.happen(serverPlayer, IncarnaPowerInstants.PLACE_BLOCK, InstantInfo.ofBlock(block.defaultBlockState()));}
    }

    //The server decides. The client shows nothing as soon as a power could cancel the action : it is told about the result anyway
    private static boolean isPrevented(Player player, InstantType type, InstantInfo info)
    {
        return player instanceof ServerPlayer serverPlayer ? PlayerComposedPowers.isPrevented(serverPlayer, type, info) : getCancelledActions(player, type, info).findAny().isPresent();
    }

    private static Stream<CancelledAction> getCancelledActions(Player player, InstantType type, InstantInfo info)
    {
        return player.getAttachedOrElse(IncarnaAttachments.CANCELLED_ACTIONS, List.of()).stream().filter(action -> action.concerns(type, info));
    }
}
