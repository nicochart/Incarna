package fr.factionbedrock.incarna.power;

import fr.factionbedrock.incarna.choice.IncarnaSpecie;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import fr.factionbedrock.incarna.registry.IncarnaPowers;
import fr.factionbedrock.incarna.tree.Mutation;
import fr.factionbedrock.incarna.tree.MutationTree;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

//What the ability key can do : every power of a mutation that waits for this key, all together.
//mutation : null for the ability of a species. level : the rank of the group of the mutation
public record PlayerAbility(@Nullable Mutation mutation, int level, List<AbilityPower> powers, List<ComposedPower> composedPowers)
{
    //null if none of the powers waits for the key
    @Nullable public static PlayerAbility of(IncarnaSpecie species)
    {
        List<AbilityPower> powers = keepAbilities(species.powers().stream());
        return powers.isEmpty() ? null : new PlayerAbility(null, 1, powers, List.of());
    }

    @Nullable public static PlayerAbility of(MutationTree tree, Mutation mutation, int level)
    {
        List<AbilityPower> powers = keepAbilities(mutation.powers().stream().map(IncarnaPowers.POWER_NAMES::get));
        List<ComposedPower> composedPowers = tree.getWorkingPowers(mutation).stream().filter(power -> power.hasInstant(IncarnaPowerInstants.ABILITY)).toList();
        return powers.isEmpty() && composedPowers.isEmpty() ? null : new PlayerAbility(mutation, level, powers, composedPowers);
    }

    private static List<AbilityPower> keepAbilities(Stream<IncarnaPower> powers) {return powers.filter(power -> power instanceof AbilityPower).map(power -> (AbilityPower) power).toList();}

    //0 for the ability of a species
    public int id() {return mutation == null ? 0 : mutation.id();}

    //the longest one : its powers wait for each other
    public PowerCooldown getCooldown(Player player)
    {
        Stream<PowerCooldown> cooldowns = Stream.concat(powers.stream().map(power -> PowerCooldown.of(player, power)), composedPowers.stream().map(power -> PowerCooldown.of(player, power)));
        return cooldowns.max(Comparator.comparingInt(PowerCooldown::left)).orElse(PowerCooldown.NONE);
    }
}
