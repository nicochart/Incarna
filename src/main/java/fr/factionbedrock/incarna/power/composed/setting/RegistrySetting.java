package fr.factionbedrock.incarna.power.composed.setting;

import fr.factionbedrock.incarna.power.composed.PowerPart;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

//Things from a registry of the game, the ones of other mods included, or whole groups (tags).
//Nothing chosen means anything, unless something is required
public class RegistrySetting<R> extends PowerSetting<List<TagOrElementLocation>>
{
    private static final int MAX_VALUES = 100;

    private final ResourceKey<? extends Registry<R>> registry;
    private boolean isRequired = false;
    private boolean isSingle = false;

    public RegistrySetting(String name, ResourceKey<? extends Registry<R>> registry) {this(name, registry, List.of());}
    public RegistrySetting(String name, ResourceKey<? extends Registry<R>> registry, String defaultValue) {this(name, registry, List.of(new TagOrElementLocation(Identifier.parse(defaultValue), false)));}

    private RegistrySetting(String name, ResourceKey<? extends Registry<R>> registry, List<TagOrElementLocation> defaultValue)
    {
        super(name, ExtraCodecs.compactListCodec(ExtraCodecs.TAG_OR_ELEMENT_ID), defaultValue);
        this.registry = registry;
    }

    public RegistrySetting<R> required()
    {
        this.isRequired = true;
        return this;
    }

    //only one thing, never a group
    public RegistrySetting<R> single()
    {
        this.isSingle = true;
        return this.required();
    }

    public ResourceKey<? extends Registry<R>> getRegistry() {return registry;}
    public boolean isSingle() {return isSingle;}
    public boolean isRequired() {return isRequired;}

    @Override public List<TagOrElementLocation> clean(List<TagOrElementLocation> values)
    {
        return values.stream().filter(value -> !isSingle || !value.tag()).distinct().limit(isSingle ? 1 : MAX_VALUES).toList();
    }

    @Override public boolean isFilled(List<TagOrElementLocation> values) {return !isRequired || !values.isEmpty();}

    public boolean matches(PowerPart part, Holder<R> thing)
    {
        List<TagOrElementLocation> values = part.get(this);
        return values.isEmpty() || values.stream().anyMatch(value -> value.tag() ? thing.is(TagKey.create(registry, value.id())) : thing.is(value.id()));
    }

    public boolean matches(PowerPart part, ResourceKey<R> thing)
    {
        List<TagOrElementLocation> values = part.get(this);
        return values.isEmpty() || values.contains(new TagOrElementLocation(thing.identifier(), false));
    }

    //for a single thing
    @Nullable public Identifier getId(PowerPart part) {return part.get(this).isEmpty() ? null : part.get(this).getFirst().id();}

    //empty if it doesn't exist (anymore)
    public Optional<Holder.Reference<R>> getHolder(PowerPart part, RegistryAccess registries)
    {
        Identifier id = this.getId(part);
        return id == null ? Optional.empty() : registries.lookup(registry).flatMap(things -> things.get(id));
    }
}
