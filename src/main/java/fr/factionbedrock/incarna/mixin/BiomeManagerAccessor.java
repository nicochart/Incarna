package fr.factionbedrock.incarna.mixin;

import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BiomeManager.class)
public interface BiomeManagerAccessor
{
    //comes from the seed of the world, and the client knows it
    @Accessor("biomeZoomSeed") long incarna$getSeed();
}
