package fr.factionbedrock.incarna.power.composed.effect;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ColorSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Optional;

//Some particles need something else : a color, a block, an item... It is given with its name in the commands, so the ones of other mods can work too
public class ParticlesEffect extends ActionEffect
{
    public static final RegistrySetting<ParticleType<?>> PARTICLE = new RegistrySetting<>("particle", Registries.PARTICLE_TYPE).single();
    public static final NumberSetting COUNT = new NumberSetting("count", 20, 1, 1000);
    public static final NumberSetting SPREAD = new NumberSetting("spread", 0.5, 0, 16, 2); //in blocks
    public static final ColorSetting COLOR = new ColorSetting("color", 0xFFFFFF);
    public static final RegistrySetting<Block> BLOCK = new RegistrySetting<>("block", Registries.BLOCK, "stone").single();
    public static final RegistrySetting<Item> ITEM = new RegistrySetting<>("item", Registries.ITEM, "apple").single();

    public ParticlesEffect() {super(ParticlesEffect::show, PARTICLE, COUNT, SPREAD, COLOR, BLOCK, ITEM);}

    private static void show(ServerPlayer player, PowerPart part)
    {
        createOptions(part, player.registryAccess()).ifPresent(particle ->
                player.level().sendParticles(particle, player.getX(), player.getY(0.5), player.getZ(), COUNT.getInt(part), part.get(SPREAD), part.get(SPREAD), part.get(SPREAD), 0.02));
    }

    //empty if the particle needs something that can't be chosen
    public static Optional<? extends ParticleOptions> createOptions(PowerPart part, RegistryAccess registries)
    {
        int color = 0xFF000000 | part.get(COLOR);
        JsonObject data = new JsonObject();
        data.addProperty("color", color);
        data.addProperty("from_color", color);
        data.addProperty("to_color", color);
        data.addProperty("scale", 1.0F);
        data.addProperty("roll", 0.0F);
        data.addProperty("delay", 0);
        data.addProperty("block_state", String.valueOf(BLOCK.getId(part)));
        data.addProperty("item", String.valueOf(ITEM.getId(part)));
        return PARTICLE.getHolder(part, registries).flatMap(particle -> particle.value().codec().codec().parse(registries.createSerializationContext(JsonOps.INSTANCE), data).result());
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power)
    {
        if (setting == COLOR) {return needs(part, "color") || needs(part, "from_color");}
        if (setting == BLOCK) {return needs(part, "block_state");}
        if (setting == ITEM) {return needs(part, "item");}
        return true;
    }

    private static boolean needs(PowerPart part, String field)
    {
        ParticleType<?> particle = PARTICLE.getId(part) == null ? null : BuiltInRegistries.PARTICLE_TYPE.getValue(PARTICLE.getId(part));
        return particle != null && particle.codec().keys(JsonOps.INSTANCE).anyMatch(key -> key.getAsString().equals(field));
    }
}
