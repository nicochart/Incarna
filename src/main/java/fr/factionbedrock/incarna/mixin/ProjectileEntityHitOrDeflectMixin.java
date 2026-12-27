package fr.factionbedrock.incarna.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Projectile.class)
public class ProjectileEntityHitOrDeflectMixin
{
    //a cancelled projectile bounces, as on a breeze
    @WrapOperation(method = "hitTargetOrDeflectSelf", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;deflection(Lnet/minecraft/world/entity/projectile/Projectile;)Lnet/minecraft/world/entity/projectile/ProjectileDeflection;"))
    private ProjectileDeflection onTryToDeflect(Entity target, Projectile projectile, Operation<ProjectileDeflection> original)
    {
        ProjectileDeflection deflection = original.call(target, projectile);
        if (deflection != ProjectileDeflection.NONE || !(target instanceof ServerPlayer player)) {return deflection;}

        InstantInfo info = InstantInfo.ofProjectile(projectile, projectile.getOwner());
        if (PlayerComposedPowers.isPrevented(player, IncarnaPowerInstants.PROJECTILE_HIT, info)) {return ProjectileDeflection.REVERSE;}
        PlayerComposedPowers.happen(player, IncarnaPowerInstants.PROJECTILE_HIT, info);
        return deflection;
    }
}
