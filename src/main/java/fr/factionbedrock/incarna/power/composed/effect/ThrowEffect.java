package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

//throws something where the player looks
public class ThrowEffect extends ActionEffect
{
    public static final ChoiceSetting PROJECTILE = new ChoiceSetting("projectile", "ender_pearl", "snowball", "egg", "arrow", "wind_charge", "small_fireball", "fireball", "dragon_fireball", "wither_skull", "experience_bottle");

    public ThrowEffect() {super(ThrowEffect::throwProjectile, PROJECTILE);}

    private static void throwProjectile(ServerPlayer player, PowerPart part)
    {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        switch (part.get(PROJECTILE).getFirst())
        {
            case "ender_pearl" -> throwItem(player, ThrownEnderpearl::new, Items.ENDER_PEARL, 1.5F, SoundEvents.ENDER_PEARL_THROW);
            case "snowball" -> throwItem(player, Snowball::new, Items.SNOWBALL, 1.5F, SoundEvents.SNOWBALL_THROW);
            case "egg" -> throwItem(player, ThrownEgg::new, Items.EGG, 1.5F, SoundEvents.EGG_THROW);
            case "experience_bottle" -> throwItem(player, ThrownExperienceBottle::new, Items.EXPERIENCE_BOTTLE, 0.7F, SoundEvents.EXPERIENCE_BOTTLE_THROW);
            case "wind_charge" -> throwItem(player, (world, thrower, stack) -> new WindCharge(player, world, player.getX(), player.getEyeY(), player.getZ()), Items.WIND_CHARGE, 1.5F, SoundEvents.WIND_CHARGE_THROW);
            case "arrow" -> throwItem(player, (world, thrower, stack) ->
            {
                Arrow arrow = new Arrow(world, thrower, stack, null);
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                return arrow;
            }, Items.ARROW, 3.0F, SoundEvents.ARROW_SHOOT);
            case "small_fireball" -> shoot(player, new SmallFireball(level, player, look), SoundEvents.BLAZE_SHOOT);
            case "fireball" -> shoot(player, new LargeFireball(level, player, look, 1), SoundEvents.GHAST_SHOOT);
            case "dragon_fireball" -> shoot(player, new DragonFireball(level, player, look), SoundEvents.ENDER_DRAGON_SHOOT);
            case "wither_skull" -> shoot(player, new WitherSkull(level, player, look), SoundEvents.WITHER_SHOOT);
        }
    }

    private static <T extends Projectile> void throwItem(ServerPlayer player, Projectile.ProjectileFactory<T> factory, Item item, float power, SoundEvent sound)
    {
        playSound(player, sound);
        ItemStack stack = item.getDefaultInstance();
        Projectile.spawnProjectileFromRotation(factory, player.level(), stack, player, 0.0F, power, 1.0F);
    }

    //fireballs are created at the feet of the one who throws them
    private static void shoot(ServerPlayer player, Projectile projectile, SoundEvent sound)
    {
        playSound(player, sound);
        projectile.setPos(player.getEyePosition().add(player.getLookAngle()).subtract(0, projectile.getBbHeight() / 2, 0));
        player.level().addFreshEntity(projectile);
    }

    private static void playSound(ServerPlayer player, SoundEvent sound)
    {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.5F, 0.4F / (player.getRandom().nextFloat() * 0.4F + 0.8F));
    }
}
