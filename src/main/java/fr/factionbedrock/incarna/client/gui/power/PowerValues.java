package fr.factionbedrock.incarna.client.gui.power;

import fr.factionbedrock.incarna.client.gui.SearchField;
import fr.factionbedrock.incarna.power.composed.PartType;
import fr.factionbedrock.incarna.power.composed.effect.ParticlesEffect;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import fr.factionbedrock.incarna.registry.IncarnaPowerConditions;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

//The things that can be chosen for a power, with their names. The ones of other mods are in the same registries
public class PowerValues
{
    public static List<Identifier> functions = List.of(); //sent by the server

    private static final Map<ResourceKey<? extends Registry<?>>, Display<?>> DISPLAYS = new HashMap<>();

    static
    {
        register(Registries.ITEM, item -> item == Items.AIR ? PowerScreen.text("power.empty_hand") : item.getDefaultInstance().getHoverName(), Item::getDefaultInstance);
        register(Registries.BLOCK, Block::getName, block -> block.asItem().getDefaultInstance());
        register(Registries.ENTITY_TYPE, EntityType::getDescription, PowerValues::getEntityIcon);
        register(Registries.FLUID, fluid -> fluid.defaultFluidState().createLegacyBlock().getBlock().getName(), fluid -> fluid.getBucket().getDefaultInstance());
        register(Registries.MOB_EFFECT, MobEffect::getDisplayName, effect -> ItemStack.EMPTY);
        register(Registries.ATTRIBUTE, attribute -> Component.translatable(attribute.getDescriptionId()), attribute -> ItemStack.EMPTY);
        register(Registries.SOUND_EVENT, PowerValues::getSubtitle, sound -> ItemStack.EMPTY);
    }

    private static <R> void register(ResourceKey<? extends Registry<R>> registry, Function<R, @Nullable Component> name, Function<R, ItemStack> icon) {DISPLAYS.put(registry, new Display<>(name, icon));}

    // ----- lists -----

    public static <R> List<Value> getValues(PartType type, RegistrySetting<R> setting)
    {
        ResourceKey<? extends Registry<R>> registry = setting.getRegistry();
        if (registry.equals(Registries.DIMENSION)) {return sort(Minecraft.getInstance().getConnection().levels().stream().map(dimension -> createValue(registry, dimension.identifier())).toList());}
        if (registry.equals(IncarnaPowerEffects.FUNCTION_ID.getRegistry())) {return sort(functions.stream().map(function -> createValue(registry, function)).toList());}
        return sort(lookup(registry).listElements().filter(thing -> canBeChosen(type, setting, thing)).map(thing -> createValue(registry, thing.key().identifier())).toList());
    }

    //The groups (tags) that contain at least one of the values, when they are useful. The ones that have a real name come first : the others are often technical
    public static <R> List<Value> getGroups(PartType type, RegistrySetting<R> setting)
    {
        ResourceKey<? extends Registry<R>> registry = setting.getRegistry();
        if (setting.isSingle() || registry.equals(Registries.DIMENSION) || registry.equals(Registries.FLUID)) {return List.of();}

        List<Value> groups = new ArrayList<>();
        lookup(registry).listTags().forEach(tag ->
        {
            List<Identifier> content = tag.stream().filter(thing -> canBeChosen(type, setting, thing)).flatMap(thing -> thing.unwrapKey().stream()).map(ResourceKey::identifier).toList();
            if (content.isEmpty()) {return;}
            TagOrElementLocation id = new TagOrElementLocation(tag.key().location(), true);
            groups.add(new Value(id, getName(registry, id), getIcon(registry, content.getFirst()), content));
        });
        return sort(groups).stream().sorted(Comparator.comparing(group -> !Language.getInstance().has(getGroupKey(registry, group.id().id())))).toList();
    }

    private static <R> HolderLookup.RegistryLookup<R> lookup(ResourceKey<? extends Registry<R>> registry) {return Minecraft.getInstance().getConnection().registryAccess().lookupOrThrow(registry);}
    private static Value createValue(ResourceKey<? extends Registry<?>> registry, Identifier id) {return new Value(new TagOrElementLocation(id, false), getName(registry, new TagOrElementLocation(id, false)), getIcon(registry, id), List.of());}

    //several things may have the same name, like the music discs : then their ids are also shown. Two groups may even have the same path
    private static List<Value> sort(List<Value> values)
    {
        Map<String, Long> names = values.stream().collect(Collectors.groupingBy(Value::searchedName, Collectors.counting()));
        return values.stream().map(value -> names.get(value.searchedName()) == 1 ? value : value.withId()).sorted(Comparator.comparing(Value::searchedName)).toList();
    }

    //leaves out what would never work
    private static boolean canBeChosen(PartType type, RegistrySetting<?> setting, Holder<?> thing)
    {
        Minecraft minecraft = Minecraft.getInstance();
        if (setting == ParticlesEffect.PARTICLE)
        {
            TagOrElementLocation id = new TagOrElementLocation(thing.unwrapKey().orElseThrow().identifier(), false);
            return ParticlesEffect.createOptions(type.create().with(ParticlesEffect.PARTICLE, List.of(id)), minecraft.getConnection().registryAccess()).isPresent();
        }
        return switch (thing.value())
        {
            case Fluid fluid -> fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState());
            case Block block -> !block.defaultBlockState().isAir();
            case Item item when item == Items.AIR -> type == IncarnaPowerConditions.HOLDING || type == IncarnaPowerInstants.ATTACK || type == IncarnaPowerInstants.KILL;
            case Item item when type == IncarnaPowerInstants.EAT -> item.components().has(DataComponents.CONSUMABLE);
            case Item item when type == IncarnaPowerConditions.WEARING ->
            {
                Equippable equippable = item.components().get(DataComponents.EQUIPPABLE);
                yield equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
            }
            case EntityType<?> entity when type == IncarnaPowerInstants.PROJECTILE_HIT -> isProjectile(entity);
            case EntityType<?> entity when type != IncarnaPowerInstants.HURT -> DefaultAttributes.hasSupplier(entity);
            case Attribute attribute -> minecraft.player.getAttributes().hasAttribute(BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute));
            default -> true;
        };
    }

    //the type doesn't say it : a creature has to be created to know
    private static boolean isProjectile(EntityType<?> type)
    {
        try {return !DefaultAttributes.hasSupplier(type) && type.create(Minecraft.getInstance().level, EntitySpawnReason.LOAD) instanceof Projectile;}
        catch (Exception e) {return false;}
    }

    // ----- names and icons -----

    public static Component getName(ResourceKey<? extends Registry<?>> registry, TagOrElementLocation value)
    {
        Identifier id = value.id();
        if (value.tag()) {return Component.translatableWithFallback(getGroupKey(registry, id), getReadableId(id));}
        if (registry.equals(IncarnaPowerEffects.FUNCTION_ID.getRegistry())) {return Component.literal(id.toString());}
        Component name = DISPLAYS.containsKey(registry) ? DISPLAYS.get(registry).getName(registry, id) : null;
        String kind = registry.equals(Registries.PARTICLE_TYPE) ? "particle" : registry.identifier().getPath().replace("worldgen/", "");
        return name != null ? name : Component.translatableWithFallback(id.toLanguageKey(kind), getReadableId(id)); //"dimension.minecraft.the_end"
    }

    public static ItemStack getIcon(ResourceKey<? extends Registry<?>> registry, Identifier id) {return DISPLAYS.containsKey(registry) ? DISPLAYS.get(registry).getIcon(registry, id) : ItemStack.EMPTY;}

    private static String getGroupKey(ResourceKey<? extends Registry<?>> registry, Identifier id) {return "tag." + registry.identifier().getPath().replace('/', '.') + "." + id.toLanguageKey().replace('/', '.');}

    //"aerial_hell" -> "Aerial Hell"
    public static String getReadableId(Identifier id) {return Arrays.stream(id.getPath().split("[_./]")).map(StringUtils::capitalize).collect(Collectors.joining(" "));}

    //many sounds have the same one, and some of them have none
    @Nullable private static Component getSubtitle(SoundEvent sound)
    {
        WeighedSoundEvents sounds = Minecraft.getInstance().getSoundManager().getSoundEvent(sound.location());
        return sounds == null ? null : sounds.getSubtitle();
    }

    private static ItemStack getEntityIcon(EntityType<?> type)
    {
        return SpawnEggItem.byId(type).map(egg -> egg.value().getDefaultInstance()).orElseGet(() -> BuiltInRegistries.ITEM.getValue(EntityType.getKey(type)).getDefaultInstance());
    }

    //content : what is in a group
    public record Value(TagOrElementLocation id, Component name, String searchedName, ItemStack icon, List<Identifier> content)
    {
        public Value(TagOrElementLocation id, Component name, ItemStack icon, List<Identifier> content) {this(id, name, SearchField.simplify(name.getString()), icon, content);}

        public Value withId() {return new Value(id, name.copy().append(" (" + (id.tag() ? id.id() : getReadableId(id.id())) + ")"), icon, content);}
        public boolean contains(String word) {return searchedName.contains(word) || id.id().toString().contains(word);}

        //"sugar" shows the sugar before the sugar cane
        public int getRank(String text)
        {
            if (searchedName.equals(text) || id.id().getPath().equals(text)) {return 0;}
            return searchedName.startsWith(text) || id.id().getPath().startsWith(text) ? 1 : 2;
        }
    }

    private record Display<R>(Function<R, @Nullable Component> name, Function<R, ItemStack> icon)
    {
        @SuppressWarnings("unchecked")
        @Nullable private R find(ResourceKey<? extends Registry<?>> registry, Identifier id) {return ((Registry<R>) BuiltInRegistries.REGISTRY.getValue(registry.identifier())).getOptional(id).orElse(null);}

        @Nullable public Component getName(ResourceKey<? extends Registry<?>> registry, Identifier id)
        {
            R thing = this.find(registry, id);
            return thing == null ? null : name.apply(thing);
        }

        public ItemStack getIcon(ResourceKey<? extends Registry<?>> registry, Identifier id)
        {
            R thing = this.find(registry, id);
            return thing == null ? ItemStack.EMPTY : icon.apply(thing);
        }
    }
}
