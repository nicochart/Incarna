package fr.factionbedrock.incarna.registry;

import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.InstantType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;

//The instants of the composed powers : what happens to the player at a precise moment. They are noticed in ComposedPowerEvents
public class IncarnaPowerInstants
{
    public static final LinkedHashMap<String, InstantType> INSTANT_NAMES = new LinkedHashMap<>();

    private static final int CLICK_DELAY = 10, DAMAGE_DELAY = 10; //in ticks

    public static final RegistrySetting<DamageType> DAMAGES = new RegistrySetting<>("damages", Registries.DAMAGE_TYPE);
    public static final RegistrySetting<EntityType<?>> ENTITIES = IncarnaPowerConditions.ENTITIES;
    public static final RegistrySetting<EntityType<?>> PROJECTILES = new RegistrySetting<>("projectiles", Registries.ENTITY_TYPE);
    public static final RegistrySetting<Item> ITEMS = IncarnaPowerConditions.ITEMS;
    public static final RegistrySetting<Block> BLOCKS = IncarnaPowerConditions.BLOCKS;
    public static final RegistrySetting<Level> DIMENSIONS = new RegistrySetting<>("dimensions", Registries.DIMENSION);
    public static final ChoiceSetting DISTANCE = new ChoiceSetting("distance", "any", "melee", "ranged");
    public static final NumberSetting HEIGHT = new NumberSetting("height", 3, 0, 1000, 1);

    //when the player wants
    public static final InstantType ABILITY = register("ability", "ability", new InstantType());

    //fights
    public static final InstantType HURT = register("fight", "hurt", new InstantType((info, part) -> DAMAGES.matches(part, info.source().typeHolder()) && (isAmongEntities(part, info.other()) || isAmongEntities(part, info.direct())), DAMAGES, ENTITIES).cancellable(DAMAGE_DELAY).withOther());
    public static final InstantType PROJECTILE_HIT = register("fight", "projectile_hit", new InstantType((info, part) -> PROJECTILES.matches(part, info.direct().typeHolder()), PROJECTILES).cancellable(DAMAGE_DELAY).withOther());
    public static final InstantType ATTACK = register("fight", "attack", new InstantType(IncarnaPowerInstants::isRightAttack, ITEMS, ENTITIES, DISTANCE).cancellable(0).withOther());
    public static final InstantType KILL = register("fight", "kill", new InstantType(IncarnaPowerInstants::isRightAttack, ITEMS, ENTITIES, DISTANCE));

    //items and blocks
    public static final InstantType USE_ITEM = register("use", "use_item", new InstantType(IncarnaPowerInstants::isRightUse, ITEMS).cancellable(CLICK_DELAY).held());
    public static final InstantType EAT = register("use", "eat", new InstantType((info, part) -> ITEMS.matches(part, info.stack().typeHolder()), ITEMS).cancellable(CLICK_DELAY).held());
    public static final InstantType PLACE_BLOCK = register("use", "place_block", new InstantType((info, part) -> BLOCKS.matches(part, info.block().typeHolder()), BLOCKS).cancellable(0));
    public static final InstantType BREAK_BLOCK = register("use", "break_block", new InstantType((info, part) -> BLOCKS.matches(part, info.block().typeHolder()), BLOCKS).cancellable(0));
    public static final InstantType USE_BLOCK = register("use", "use_block", new InstantType((info, part) -> BLOCKS.matches(part, info.block().typeHolder()), BLOCKS).cancellable(CLICK_DELAY).held());

    //movements
    public static final InstantType JUMP = register("move", "jump", new InstantType());
    public static final InstantType LAND = register("move", "land", new InstantType((info, part) -> info.height() >= part.get(HEIGHT), HEIGHT));
    public static final InstantType CHANGE_DIMENSION = register("move", "change_dimension", new InstantType((info, part) -> DIMENSIONS.matches(part, info.dimension()), DIMENSIONS));
    public static final InstantType SLEEP = register("move", "sleep", new InstantType().cancellable(CLICK_DELAY).held());

    //the client begins them by itself, so it has to know when they are cancelled
    public static final List<InstantType> STARTED_BY_CLIENT = List.of(USE_ITEM, EAT, PLACE_BLOCK, BREAK_BLOCK, USE_BLOCK);

    public static InstantType register(String category, String name, InstantType instant)
    {
        instant.setName(category, name);
        INSTANT_NAMES.put(name, instant);
        return instant;
    }

    private static boolean isAmongEntities(PowerPart part, @Nullable Entity entity) {return entity == null ? part.get(ENTITIES).isEmpty() : ENTITIES.matches(part, entity.typeHolder());}

    //on a creature, the hand often does something by itself (a trade, a saddle...) : only the chosen items count
    private static boolean isRightUse(InstantInfo info, PowerPart part) {return ITEMS.matches(part, info.stack().typeHolder()) && (info.other() == null || !part.get(ITEMS).isEmpty());}

    private static boolean isRightAttack(InstantInfo info, PowerPart part)
    {
        boolean isRightDistance = DISTANCE.is(part, "any") || DISTANCE.is(part, "melee") == info.source().isDirect();
        return isRightDistance && ITEMS.matches(part, info.stack().typeHolder()) && isAmongEntities(part, info.other());
    }
}
