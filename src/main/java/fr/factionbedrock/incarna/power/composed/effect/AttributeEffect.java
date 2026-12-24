package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.Optional;

//speed, size, jump strength, reach...
public class AttributeEffect extends EffectType
{
    public static final RegistrySetting<Attribute> ATTRIBUTE = new RegistrySetting<>("attribute", Registries.ATTRIBUTE).single();
    public static final ChoiceSetting OPERATION = new ChoiceSetting("operation", "percent", "add", "percent_of_total");
    public static final NumberSetting AMOUNT = new NumberSetting("amount", 20, -100000, 100000, 4); //in percents, unless it is added
    public static final NumberSetting DURATION = StatusEffect.DURATION;

    public AttributeEffect() {super(ATTRIBUTE, OPERATION, AMOUNT, DURATION);}

    @Override public boolean isLasting(PowerPart part) {return true;}

    @Override public void run(ServerPlayer player, PowerPart part, InstantInfo info, Identifier id) {PlayerComposedPowers.of(player).keepFor(part, id, DURATION.getTicks(part));}

    @Override public void start(ServerPlayer player, PowerPart part, Identifier id)
    {
        this.getInstance(player, part).ifPresent(attribute -> attribute.addOrUpdateTransientModifier(createModifier(part, id)));
    }

    @Override public void stop(ServerPlayer player, PowerPart part, Identifier id) {this.getInstance(player, part).ifPresent(attribute -> attribute.removeModifier(id));}

    private Optional<AttributeInstance> getInstance(ServerPlayer player, PowerPart part)
    {
        return ATTRIBUTE.getHolder(part, player.registryAccess()).map(player::getAttribute);
    }

    public static AttributeModifier createModifier(PowerPart part, Identifier id)
    {
        double amount = part.get(AMOUNT);
        return switch (part.get(OPERATION).getFirst())
        {
            case "add" -> new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE);
            case "percent_of_total" -> new AttributeModifier(id, amount / 100, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            default -> new AttributeModifier(id, amount / 100, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        };
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power) {return setting != DURATION || power.hasInstant();}
}
