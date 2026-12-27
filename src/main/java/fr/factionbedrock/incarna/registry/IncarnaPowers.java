package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.power.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;

import java.util.LinkedHashMap;

public class IncarnaPowers
{
    public static LinkedHashMap<String, IncarnaPower> POWER_NAMES = new LinkedHashMap<String, IncarnaPower>();
    public static IncarnaPower VEGAN = register("vegan", new FoodRestrictionPower((stack) -> {return !stack.is(IncarnaTags.Items.MEAT);}));
    public static IncarnaPower CARNIVORE = register("carnivore", new FoodRestrictionPower((stack) -> {return stack.is(IncarnaTags.Items.MEAT);}));
    public static IncarnaPower PREVENT_BOW_USE = register("prevent_bow_use", new ItemUseRestrictionPower((stack) -> {return !stack.is(Items.BOW);}));
    public static IncarnaPower CONSTANT_FIRE_RESISTANCE_EFFECT = register("constant_fire_resistance_effect", new ConstantStatusEffectPower(MobEffects.FIRE_RESISTANCE));
    public static IncarnaPower CONSTANT_SLOW_FALLING_EFFECT = register("constant_slow_falling_effect", new ConstantStatusEffectPower(MobEffects.SLOW_FALLING));
    public static IncarnaPower CONSTANT_SPEED_EFFECT = register("constant_speed_effect", new ConstantStatusEffectPower(MobEffects.SPEED, IncarnaPowers::levelScaler_0_2).hasRanks(true));
    public static IncarnaPower CONSTANT_NIGHT_VISION_EFFECT = register("constant_night_vision_effect", new ConstantStatusEffectPower(MobEffects.NIGHT_VISION));
    public static IncarnaPower CONSTANT_SPEED_MODIFIER = register("constant_speed_modifier", new AttributeModifierPower(Attributes.MOVEMENT_SPEED, AttributeModifierPower.SPEED_MODIFIER, 0.02, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * modifierInfo.baseModifierValue();}, AttributeModifier.Operation.ADD_VALUE).hasRanks(true));
    public static IncarnaPower CONSTANT_JUMP_STRENGTH_MODIFIER = register("constant_jump_strength_modifier", new AttributeModifierPower(Attributes.JUMP_STRENGTH, AttributeModifierPower.JUMP_STRENGTH_MODIFIER, 0.1, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * modifierInfo.baseModifierValue();}, AttributeModifier.Operation.ADD_VALUE).hasRanks(true));
    public static IncarnaPower CONSTANT_ARMOR_MODIFIER = register("constant_armor_modifier", new AttributeModifierPower(Attributes.ARMOR, AttributeModifierPower.ARMOR_MODIFIER, 0.5, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * modifierInfo.baseModifierValue();}, AttributeModifier.Operation.ADD_VALUE).hasRanks(true));
    public static IncarnaPower CONSTANT_SCALE_MODIFIER = register("constant_scale_modifier", new AttributeModifierPower(Attributes.SCALE, AttributeModifierPower.SCALE_MODIFIER, 0.5, (modifierInfo) -> {return modifierInfo.baseModifierValue();}, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    public static IncarnaPower INCREASED_FALL_DAMAGE = register("increased_fall_damage", new DamageSufferedModifierPower(DamageTypes.FALL, 3.0F, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * (float)modifierInfo.baseModifierValue();}, DamageSufferedModifierPower.Operation.MULTIPLY).hasRanks(true));
    public static IncarnaPower CANCEL_PROJECTILE_DAMAGE = register("cancel_projectile_damage", new CancelDamageSufferedPower((damageInfo -> {return damageInfo.damageSource().getDirectEntity() instanceof Projectile;})));
    public static IncarnaPower CANCEL_LOW_FALL_DAMAGE = register("cancel_low_fall_damage", new CancelDamageSufferedPower((damageInfo -> {return (damageInfo.damageSource().is(DamageTypes.FALL) || damageInfo.damageSource().is(DamageTypes.ENDER_PEARL)) && damageInfo.amount() < 6.0F;})));
    public static IncarnaPower HEAL_IN_WATER = register("heal_in_water", new HealOrDamageOverTimePower(1.0F, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * (float)modifierInfo.baseModifierValue();}, (player) -> {return player.isInWater();}).hasRanks(true));
    public static IncarnaPower DAMAGE_IN_WATER = register("damage_in_water", new HealOrDamageOverTimePower(-1.0F, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * (float)modifierInfo.baseModifierValue();}, (player) -> {return player.isInWater();}).hasRanks(true));
    public static IncarnaPower DAMAGE_IN_NETHER = register("damage_in_nether", new HealOrDamageOverTimePower(-1.0F, (modifierInfo) -> {return 0.5F * levelScaler_1_3(modifierInfo.level()) * (float)modifierInfo.baseModifierValue();}, (player) -> {return player.level().dimensionTypeRegistration().is(BuiltinDimensionTypes.NETHER);}).hasRanks(true));
    public static IncarnaPower FIRE_RESISTANCE_ABILITY = register("fire_resistance_ability", new StatusEffectAbilityPower(Items.MAGMA_CREAM, (level) -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 300, 0)));
    public static IncarnaPower SLOW_FALLING_ABILITY = register("slow_falling_ability", new StatusEffectAbilityPower(Items.PHANTOM_MEMBRANE, (level) -> new MobEffectInstance(MobEffects.SLOW_FALLING, 300, levelScaler_0_2(level))));
    public static IncarnaPower SPEED_ABILITY = register("speed_ability", new StatusEffectAbilityPower(Items.SUGAR, (level) -> new MobEffectInstance(MobEffects.SPEED, 300, levelScaler_0_2(level))).hasRanks(true));
    public static IncarnaPower THROW_ENDERPEARL_ABILITY = register("throw_enderpearl_ability", new ThrowEnderPearlAbilityPower());
    public static IncarnaPower TELEPORT_ON_PROJECTILE_DAMAGE = register("teleport_on_projectile_damage", new TeleportOnProjectileHitOrDeflectPower(projectile -> {return projectile instanceof AbstractArrow || projectile instanceof ThrowableProjectile && !(projectile instanceof AbstractThrownPotion);}));

    public static IncarnaPower register(String name, IncarnaPower power)
    {
        power.setName(name);
        POWER_NAMES.put(name, power);
        return power;
    }

    public static boolean hasRanks(String name) {return POWER_NAMES.containsKey(name) && POWER_NAMES.get(name).hasRanks();}

    //level of a power : the rank of the group it comes from, from 1 to 3
    public static int levelScaler_1_3(int level)
    {
        return levelScaler_0_2(level) + 1;
    }

    public static int levelScaler_0_2(int level)
    {
        return Math.clamp(level - 1, 0, 2);
    }
}
