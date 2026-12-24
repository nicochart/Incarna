package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.condition.*;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.MutationSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

//The conditions of the composed powers : what is true or false at any time
public class IncarnaPowerConditions
{
    public static final LinkedHashMap<String, ConditionType> CONDITION_NAMES = new LinkedHashMap<>();

    public static final RegistrySetting<Level> DIMENSIONS = new RegistrySetting<>("dimensions", Registries.DIMENSION).required();
    public static final RegistrySetting<Biome> BIOMES = new RegistrySetting<>("biomes", Registries.BIOME).required();
    public static final RegistrySetting<Fluid> FLUIDS = new RegistrySetting<>("fluids", Registries.FLUID);
    public static final RegistrySetting<Block> BLOCKS = new RegistrySetting<>("blocks", Registries.BLOCK);
    public static final RegistrySetting<Item> ITEMS = new RegistrySetting<>("items", Registries.ITEM);
    public static final RegistrySetting<MobEffect> STATUS_EFFECTS = new RegistrySetting<>("effects", Registries.MOB_EFFECT);
    public static final RegistrySetting<EntityType<?>> ENTITIES = new RegistrySetting<>("entities", Registries.ENTITY_TYPE);
    public static final MutationSetting MUTATIONS = new MutationSetting("mutations");
    public static final ChoiceSetting HAND = new ChoiceSetting("hand", "any", "main", "off");
    public static final TagOrElementLocation EMPTY_HAND = new TagOrElementLocation(Identifier.withDefaultNamespace("air"), false); //can be chosen among the items
    public static final ChoiceSetting PHASES = new ChoiceSetting("phases", Arrays.stream(MoonPhase.values()).map(MoonPhase::getSerializedName).toArray(String[]::new)).several();

    //where the player is
    public static final ConditionType DIMENSION = register("place", "dimension", new ConditionType((player, part) -> DIMENSIONS.matches(part, player.level().dimension()), DIMENSIONS));
    public static final ConditionType BIOME = register("place", "biome", new ConditionType((player, part) -> BIOMES.matches(part, player.level().getBiome(player.blockPosition())), BIOMES));
    public static final ConditionType FLUID = register("place", "fluid", new ConditionType((player, part) -> isInFluid(player, fluid -> FLUIDS.matches(part, fluid)), FLUIDS));
    public static final ConditionType ON_BLOCK = register("place", "on_block", new ConditionType((player, part) -> player.onGround() && BLOCKS.matches(part, player.getBlockStateOn().typeHolder()), BLOCKS));
    public static final ConditionType NEAR_BLOCK = register("place", "near_block", new NearBlockCondition());
    public static final ConditionType ALTITUDE = register("place", "altitude", new LimitCondition(Player::getBlockY, new NumberSetting("height", 64, -2048, 2048)));
    public static final ConditionType LIGHT = register("place", "light", new LightCondition());
    public static final ConditionType SKY = register("place", "sky", new ConditionType((player, part) -> player.level().canSeeSky(BlockPos.containing(player.getEyePosition()))));

    //when
    public static final ConditionType TIME = register("time", "time", new TimeCondition());
    public static final ConditionType MOON = register("time", "moon", new ConditionType((player, part) -> PHASES.is(part, getMoonPhase(player).getSerializedName()), PHASES));
    public static final ConditionType RAIN = register("time", "rain", new ConditionType((player, part) -> isUnderRain(player)));

    //what the player is doing
    public static final ConditionType ACTIVITY = register("activity", "activity", new ActivityCondition());
    public static final ConditionType HOLDING = register("activity", "holding", new ConditionType((player, part) ->
            !HAND.is(part, "off") && isHolding(player.getMainHandItem(), part) || !HAND.is(part, "main") && isHolding(player.getOffhandItem(), part), ITEMS, HAND));
    public static final ConditionType WEARING = register("activity", "wearing", new ConditionType((player, part) ->
            Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET).map(player::getItemBySlot).anyMatch(stack -> !stack.isEmpty() && ITEMS.matches(part, stack.typeHolder())), ITEMS));

    //how the player is
    public static final ConditionType ON_FIRE = register("state", "on_fire", new ConditionType((player, part) -> player.isOnFire()));
    public static final ConditionType HEALTH = register("state", "health", new LimitCondition(Player::getHealth, new NumberSetting("health", 10, 0, 1024, 1)));
    public static final ConditionType HUNGER = register("state", "hunger", new LimitCondition(player -> player.getFoodData().getFoodLevel(), new NumberSetting("food", 6, 0, 20)));
    public static final ConditionType AIR = register("state", "air", new LimitCondition(player -> Math.ceil(player.getAirSupply() / 30.0), new NumberSetting("bubbles", 3, 0, 10)));
    public static final ConditionType EFFECT = register("state", "effect", new ConditionType((player, part) -> player.getActiveEffects().stream().anyMatch(effect -> STATUS_EFFECTS.matches(part, effect.getEffect())), STATUS_EFFECTS));
    public static final ConditionType MUTATION = register("state", "mutation", new ConditionType((player, part) -> part.get(MUTATIONS).stream().anyMatch(id -> PlayerHelper.getPlayerProgress(player).getRank(id) > 0), MUTATIONS));

    //who is around
    public static final ConditionType NEAR_ENTITY = register("around", "near_entity", new NearEntityCondition((player, entity, part) ->
            entity instanceof LivingEntity && !(entity instanceof ArmorStand) && ENTITIES.matches(part, entity.typeHolder()), ENTITIES, NearEntityCondition.DISTANCE));
    public static final ConditionType NEAR_ALLY = register("around", "near_ally", new NearEntityCondition((player, entity, part) ->
            entity instanceof Player ally && PlayerHelper.arePlayersInSameTeam(player, ally), NearEntityCondition.DISTANCE));

    public static ConditionType register(String category, String name, ConditionType condition)
    {
        condition.setName(category, name);
        CONDITION_NAMES.put(name, condition);
        return condition;
    }

    private static boolean isHolding(ItemStack stack, PowerPart part) {return stack.isEmpty() ? part.get(ITEMS).contains(EMPTY_HAND) : ITEMS.matches(part, stack.typeHolder());}

    //the liquids of other mods don't always say that the player is in them, so the blocks are looked at
    private static boolean isInFluid(ServerPlayer player, Predicate<Holder<Fluid>> filter)
    {
        for (BlockPos pos : BlockPos.betweenClosed(player.getBoundingBox().deflate(0.001)))
        {
            FluidState state = player.level().getFluidState(pos);
            if (state.isEmpty() || pos.getY() + state.getHeight(player.level(), pos) <= player.getY()) {continue;}
            Fluid fluid = state.getType() instanceof FlowingFluid flowingFluid ? flowingFluid.getSource() : state.getType();
            if (filter.test(fluid.builtInRegistryHolder())) {return true;}
        }
        return false;
    }

    private static boolean isUnderRain(ServerPlayer player)
    {
        BlockPos feet = player.blockPosition();
        return player.level().isRainingAt(feet) || player.level().isRainingAt(BlockPos.containing(player.getX(), player.getBoundingBox().maxY, player.getZ()));
    }

    private static MoonPhase getMoonPhase(ServerPlayer player)
    {
        long day = Math.floorDiv(player.level().getOverworldClockTime(), (long) MoonPhase.PHASE_LENGTH);
        return MoonPhase.values()[(int) Math.floorMod(day, (long) MoonPhase.COUNT)];
    }
}
