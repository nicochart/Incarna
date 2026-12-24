package fr.factionbedrock.incarna.power.composed;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

//What has just happened. Everything that has nothing to do with it is null, or empty.
//other : the attacker, or the one who is attacked. direct : the projectile, or the attacker if there is none
public record InstantInfo(@Nullable Entity other, @Nullable Entity direct, @Nullable DamageSource source, ItemStack stack, @Nullable BlockState block, @Nullable ResourceKey<Level> dimension, double height)
{
    public static final InstantInfo NOTHING = new InstantInfo(null, null, null, ItemStack.EMPTY, null, null, 0);

    public static InstantInfo ofDamage(DamageSource source, @Nullable Entity other)
    {
        ItemStack weapon = source.getWeaponItem();
        return new InstantInfo(other, source.getDirectEntity(), source, weapon == null ? ItemStack.EMPTY : weapon.copy(), null, null, 0);
    }

    public static InstantInfo ofProjectile(Entity projectile, @Nullable Entity owner) {return new InstantInfo(owner, projectile, null, ItemStack.EMPTY, null, null, 0);}
    public static InstantInfo ofItem(ItemStack stack) {return ofItem(stack, null);}
    public static InstantInfo ofItem(ItemStack stack, @Nullable Entity target) {return new InstantInfo(target, null, null, stack.copy(), null, null, 0);}
    public static InstantInfo ofBlock(BlockState block) {return new InstantInfo(null, null, null, ItemStack.EMPTY, block, null, 0);}
    public static InstantInfo ofDimension(ResourceKey<Level> dimension) {return new InstantInfo(null, null, null, ItemStack.EMPTY, null, dimension, 0);}
    public static InstantInfo ofFall(double height) {return new InstantInfo(null, null, null, ItemStack.EMPTY, null, null, height);}
}
