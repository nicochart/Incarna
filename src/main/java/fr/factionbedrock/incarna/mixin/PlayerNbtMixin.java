package fr.factionbedrock.incarna.mixin;

import fr.factionbedrock.incarna.registry.IncarnaTrackedData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerNbtMixin
{
    private static String incarna_experience = "incarna_experience";
    private static String team = "team";
    private static String species = "species";

    @Inject(at = @At("RETURN"), method = "readAdditionalSaveData")
    private void read(ValueInput nbt, CallbackInfo info)
    {
        Player player = (Player) (Object) this;
        nbt.getInt(incarna_experience).ifPresent((value) -> player.getEntityData().set(IncarnaTrackedData.INCARNA_EXPERIENCE, value));
        nbt.getString(team).ifPresent((value) -> player.getEntityData().set(IncarnaTrackedData.TEAM, value));
        nbt.getString(species).ifPresent((value) -> player.getEntityData().set(IncarnaTrackedData.SPECIES, value));
    }

    @Inject(at = @At("RETURN"), method = "addAdditionalSaveData")
    private void write(ValueOutput nbt, CallbackInfo info)
    {
        Player player = (Player) (Object) this;
        nbt.putInt(incarna_experience, player.getEntityData().get(IncarnaTrackedData.INCARNA_EXPERIENCE));
        nbt.putString(team, player.getEntityData().get(IncarnaTrackedData.TEAM));
        nbt.putString(species, player.getEntityData().get(IncarnaTrackedData.SPECIES));
    }
}
