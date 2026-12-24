package fr.factionbedrock.incarna.power.composed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;

import java.util.List;

//What a power does : every effect of the list. chance : in percents
public record PowerOutcome(double chance, List<PowerPart> effects)
{
    public static final NumberSetting CHANCE = new NumberSetting("chance", 100, 0, 100, 1);

    public static final Codec<PowerOutcome> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.xmap(CHANCE::clean, chance -> chance).optionalFieldOf("chance", CHANCE.getDefaultValue()).forGetter(PowerOutcome::chance),
            PowerPart.codec(IncarnaPowerEffects.EFFECT_NAMES::get).listOf().fieldOf("effects").forGetter(PowerOutcome::effects)
    ).apply(instance, PowerOutcome::new));

    public PowerOutcome withChance(double chance) {return new PowerOutcome(CHANCE.clean(chance), effects);}
    public PowerOutcome withEffects(List<PowerPart> effects) {return new PowerOutcome(chance, effects);}

    public boolean cancels() {return effects.stream().anyMatch(effect -> effect.type() == IncarnaPowerEffects.CANCEL);}
}
