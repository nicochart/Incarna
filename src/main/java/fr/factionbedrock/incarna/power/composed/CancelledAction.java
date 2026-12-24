package fr.factionbedrock.incarna.power.composed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;

import java.util.List;

//Something that the player can't do for now. The client has to know it, otherwise it would show the beginning of the action.
//isCertain : false if the server has to draw it, or has something else to do
public record CancelledAction(PowerPart instant, boolean isCertain)
{
    public static final Codec<List<CancelledAction>> LIST_CODEC = RecordCodecBuilder.<CancelledAction>create(instance -> instance.group(
            PowerPart.codec(IncarnaPowerInstants.INSTANT_NAMES::get).fieldOf("instant").forGetter(CancelledAction::instant),
            Codec.BOOL.fieldOf("certain").forGetter(CancelledAction::isCertain)
    ).apply(instance, CancelledAction::new)).listOf();

    public boolean concerns(InstantType type, InstantInfo info) {return instant.type() == type && type.matches(instant, info);}
}
