package fr.factionbedrock.incarna.power;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import fr.factionbedrock.incarna.tree.Mutation;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

//what the ability key can do : every power of a mutation that waits for this key, all together
public record PlayerAbility(Mutation mutation, List<ComposedPower> powers)
{
    //null if none of the powers waits for the key
    @Nullable public static PlayerAbility of(MutationTree tree, Mutation mutation)
    {
        List<ComposedPower> powers = tree.getWorkingPowers(mutation).stream().filter(power -> power.hasInstant(IncarnaPowerInstants.ABILITY)).toList();
        return powers.isEmpty() ? null : new PlayerAbility(mutation, powers);
    }

    public int id() {return mutation.id();}

    //the longest one : its powers wait for each other
    public PowerCooldown getCooldown(Player player)
    {
        return powers.stream().map(power -> PowerCooldown.of(player, power)).max(Comparator.comparingInt(PowerCooldown::left)).orElse(PowerCooldown.NONE);
    }
}
