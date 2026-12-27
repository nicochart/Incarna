package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.Incarna;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public class IncarnaTags
{
    public static class EntityTypes
    {
        public static final TagKey<EntityType<?>> HOSTILE = tag("hostile");
        public static final TagKey<EntityType<?>> BOSS = tag("boss");

        private static TagKey<EntityType<?>> tag(String name) {return TagKey.create(Registries.ENTITY_TYPE, Incarna.id(name));}
    }
}
