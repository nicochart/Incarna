package fr.factionbedrock.incarna.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.factionbedrock.incarna.power.ActionOnProjectileHitPower;
import fr.factionbedrock.incarna.power.IncarnaPower;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
public class ProjectileEntityHitOrDeflectMixin
{
    @Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
    private void onHitOrDeflect(HitResult hitResult, CallbackInfoReturnable<ProjectileDeflection> cir)
    {
        Projectile projectile = (Projectile) (Object) this;

        if (!(hitResult instanceof EntityHitResult entityHitResult)) {return;}

        Entity target = entityHitResult.getEntity();
        if (target instanceof ServerPlayer player)
        {
            for (IncarnaPower power : PlayerHelper.getAllPowersFrom(player).keySet())
            {
                if (power instanceof ActionOnProjectileHitPower actionPower)
                {
                    actionPower.tryTick(player, projectile);
                    if (actionPower.shouldCancelHitOrDeflect(projectile))
                    {
                        cir.setReturnValue(ProjectileDeflection.REVERSE);
                        cir.cancel();
                    }
                }
            }
        }
    }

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
