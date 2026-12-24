package fr.factionbedrock.incarna.util;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.choice.IncarnaChoice;
import fr.factionbedrock.incarna.choice.IncarnaSpecie;
import fr.factionbedrock.incarna.choice.IncarnaTeam;
import fr.factionbedrock.incarna.config.ServerLoadedConfig;
import fr.factionbedrock.incarna.power.AbilityPower;
import fr.factionbedrock.incarna.power.IncarnaPower;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.packet.MutationChoiceC2SData;
import fr.factionbedrock.incarna.registry.*;
import fr.factionbedrock.incarna.tree.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

public class PlayerHelper
{
    private static final int INACTIVITY_DELAY = 60000; //in milliseconds

    public static PlayerProgress getPlayerProgress(Player player) {return player.getAttachedOrElse(IncarnaAttachments.PLAYER_PROGRESS, PlayerProgress.NEW);}
    public static int getPlayerIncarnaLevel(Player player) {return getPlayerProgress(player).getLevel();}
    public static IncarnaTeam getPlayerTeam(Player player) {return IncarnaTeams.TEAM_NAMES.get(player.getEntityData().get(IncarnaTrackedData.TEAM));}
    public static IncarnaSpecie getPlayerSpecies(Player player) {return IncarnaSpecies.SPECIES_NAMES.get(player.getEntityData().get(IncarnaTrackedData.SPECIES));}

    //the server has the tree of the world, the client only has a copy
    public static MutationTree getMutationTree(Player player)
    {
        return player instanceof ServerPlayer serverPlayer ? MutationTreeSavedData.get(serverPlayer.level().getServer()).getTree() : ServerLoadedTree.TREE;
    }

    //the starting point is the team of a player, who has no ally after losing it. Without any starting point in the tree, the choice blocks are used
    public static boolean arePlayersInSameTeam(Player player1, Player player2)
    {
        if (getMutationTree(player1).getStarts().isEmpty()) {return getPlayerTeam(player1) == getPlayerTeam(player2);}
        int start = getPlayerProgress(player1).start();
        return start != 0 && start == getPlayerProgress(player2).start();
    }

    //levels are useless as long as the tree has no starting point
    public static boolean canGainIncarnaExperience(Player player) {return !player.isSpectator() && !getMutationTree(player).getStarts().isEmpty();}

    //called every second
    public static void updatePlayerExperience(ServerPlayer player)
    {
        if (!canGainIncarnaExperience(player)) {return;}

        boolean isActive = Util.getMillis() - player.getLastActionTime() < INACTIVITY_DELAY;
        if (isActive) {deltaPlayerIncarnaExperience(player, ExperienceDeltaReasons.TIME);}

        List<Identifier> visitedBiomes = player.getAttachedOrElse(IncarnaAttachments.VISITED_BIOMES, List.of());
        player.level().getBiome(player.blockPosition()).unwrapKey().map(ResourceKey::identifier).filter(biome -> !visitedBiomes.contains(biome)).ifPresent(biome ->
        {
            List<Identifier> newVisitedBiomes = new ArrayList<>(visitedBiomes);
            newVisitedBiomes.add(biome);
            player.setAttached(IncarnaAttachments.VISITED_BIOMES, List.copyOf(newVisitedBiomes));
            deltaPlayerIncarnaExperience(player, ExperienceDeltaReasons.NEW_BIOME);
        });
    }

    public static void deltaPlayerIncarnaExperience(Player player, ExperienceDeltaReason reason) {deltaPlayerIncarnaExperience(player, reason, 1);}

    public static void deltaPlayerIncarnaExperience(Player player, ExperienceDeltaReason reason, int times)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || !canGainIncarnaExperience(player)) {return;}

        PlayerProgress progress = getPlayerProgress(player);
        PlayerProgress newProgress = progress.withExperience(applyConfigMultiplier(reason.time()) * times, applyConfigMultiplier(reason.actions()) * times, getMutationTree(player).levels());
        player.setAttached(IncarnaAttachments.PLAYER_PROGRESS, newProgress);
        if (newProgress.getLevel() > progress.getLevel()) {onPlayerLevelUp(serverPlayer);}
    }

    private static float applyConfigMultiplier(int delta) {return delta * (delta > 0 ? ServerLoadedConfig.XP_GAIN_MULTIPLIER : ServerLoadedConfig.XP_LOSS_MULTIPLIER);}

    public static void onPlayerLevelUp(ServerPlayer player)
    {
        Component treeKey = Component.keybind("key." + Incarna.MOD_ID + ".tree").withStyle(ChatFormatting.YELLOW);
        player.sendSystemMessage(Component.translatable("message." + Incarna.MOD_ID + ".level_up", getPlayerIncarnaLevel(player), treeKey).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.5F, 1.0F);
    }

    //the server works everything out again : nothing happens if it doesn't find what the player has been told
    public static void onPlayerChooseMutation(ServerPlayer player, MutationChoiceC2SData choice)
    {
        PlayerProgress progress = getPlayerProgress(player);
        PlayerProgress newProgress = new PlayerChoices(getMutationTree(player), progress).take(choice.id(), choice.pathId());
        boolean isExpected = progress.getRank(choice.id()) + 1 == choice.rank() && newProgress != null && progress.getLevel() - newProgress.getLevel() == choice.lostLevels();
        if (isExpected) {player.setAttached(IncarnaAttachments.PLAYER_PROGRESS, newProgress);}
    }

    //the tree may have changed since the last time
    public static void adaptPlayerProgress(ServerPlayer player)
    {
        PlayerProgress progress = getPlayerProgress(player), newProgress = progress.adaptedTo(getMutationTree(player));
        if (newProgress.equals(progress)) {return;}

        player.setAttached(IncarnaAttachments.PLAYER_PROGRESS, newProgress);
        int givenBackPoints = newProgress.points() - progress.points();
        if (givenBackPoints > 0)
        {
            Component treeKey = Component.keybind("key." + Incarna.MOD_ID + ".tree").withStyle(ChatFormatting.YELLOW);
            player.sendSystemMessage(Component.translatable("message." + Incarna.MOD_ID + ".tree_changed", givenBackPoints, treeKey).withStyle(ChatFormatting.GREEN));
        }
    }

    //the client opens the tree, unless the player has already chosen
    public static void proposeStartingPoint(ServerPlayer player)
    {
        if (getPlayerProgress(player).carriesNothing() && !getMutationTree(player).getStarts().isEmpty()) {ServerPlayNetworking.send(player, new IncarnaData("choose_start"));}
    }

    //only with cheats
    public static void givePlayerLevel(ServerPlayer player)
    {
        PlayerProgress progress = getPlayerProgress(player);
        if (progress.getLevel() < getMutationTree(player).levels().maxLevel()) {player.setAttached(IncarnaAttachments.PLAYER_PROGRESS, progress.withPoint());}
    }

    public static void updatePlayerChoice(Player player, EntityDataAccessor<String> choiceTrackedData, IncarnaChoice previousChoice, IncarnaChoice newChoice)
    {
        player.getEntityData().set(choiceTrackedData, newChoice.name());
        PlayerHelper.onPlayerChangeTeamOrSpecies(player, previousChoice, newChoice);
    }

    public static void onPlayerChangeTeamOrSpecies(Player player, IncarnaChoice previousChoice, IncarnaChoice newChoice)
    {
        String folder = newChoice instanceof IncarnaTeam ? "team/" : "species/";
        if (player instanceof ServerPlayer serverPlayer)
        {
            IncarnaHelper.runFunction(serverPlayer, folder + newChoice.name());
            removeModifiersOnPlayerChangeTeamOrSpecies(serverPlayer, previousChoice);
            resetPlayerProgress(serverPlayer);
        }
    }

    //true if cheats are enabled for this player
    public static boolean canEditMutationTree(Player player) {return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);}

    public static boolean canUseAbility(Player player) {return !player.hasEffect(IncarnaMobEffects.ABILITY_COOLDOWN) && hasAbility(player);}
    public static boolean hasAbility(Player player) {return hasPowerAbility(player) || getComposedPowersFrom(player).stream().anyMatch(power -> power.hasInstant(IncarnaPowerInstants.ABILITY));}
    private static boolean hasPowerAbility(Player player) {return getPlayerSpecies(player).hasAbility() || getAllPowersFrom(player).keySet().stream().anyMatch(power -> power instanceof AbilityPower);}

    public static void onPlayerUseAbility(ServerPlayer player)
    {
        PlayerHelper.getAllPowersFrom(player).forEach((power, level) ->
        {
            if (power instanceof AbilityPower abilityPower)
            {
                abilityPower.tryTick(player, level);
            }
        });
        IncarnaSpecie playerSpecie = PlayerHelper.getPlayerSpecies(player);
        IncarnaHelper.runFunction(player, "ability/" + playerSpecie.name());

        //each composed ability has its own cooldown : the key works again as soon as one of them is ready
        List<ComposedPower> composedAbilities = PlayerComposedPowers.happen(player, IncarnaPowerInstants.ABILITY, InstantInfo.NOTHING);
        int cooldown = hasPowerAbility(player) ? 600 : composedAbilities.stream().mapToInt(power -> (int) Math.ceil(power.cooldown() * 20)).min().orElse(0);
        if (cooldown > 0) {player.addEffect(new MobEffectInstance(IncarnaMobEffects.ABILITY_COOLDOWN, cooldown));}
    }

    //power -> level. The level is the rank of the mutation, and always 1 for the team and the species
    public static Map<IncarnaPower, Integer> getAllPowersFrom(Player player)
    {
        IncarnaTeam playerTeam = getPlayerTeam(player);
        IncarnaSpecie playerSpecies = getPlayerSpecies(player);

        Map<IncarnaPower, Integer> powers = new LinkedHashMap<>();
        playerTeam.powers().forEach(power -> powers.put(power, 1));
        playerSpecies.powers().forEach(power -> powers.put(power, 1));

        PlayerProgress progress = getPlayerProgress(player);
        if (progress.mutations().isEmpty()) {return powers;}
        for (TreeNode group : getMutationTree(player).nodes())
        {
            for (Mutation mutation : group.mutations())
            {
                int rank = progress.getRank(mutation.id());
                if (rank == 0) {continue;}
                mutation.powers().stream().map(IncarnaPowers.POWER_NAMES::get).filter(Objects::nonNull).forEach(power -> powers.merge(power, rank, Math::max));
            }
        }
        return powers;
    }

    //the powers composed in the game, from the mutations only. A power that comes from several mutations only counts once
    public static List<ComposedPower> getComposedPowersFrom(Player player)
    {
        PlayerProgress progress = getPlayerProgress(player);
        MutationTree tree = getMutationTree(player);
        Stream<Mutation> mutations = tree.nodes().stream().flatMap(group -> group.mutations().stream()).filter(mutation -> progress.getRank(mutation.id()) > 0);
        Set<Integer> powerIds = mutations.flatMap(mutation -> mutation.composedPowers().stream()).collect(Collectors.toSet());
        return tree.composedPowers().stream().filter(power -> powerIds.contains(power.id()) && power.isComplete()).toList();
    }

    //a mutation can be lost, or changed by the creator of the tree while the player is away
    public static void removeLostPowers(ServerPlayer player, Map<IncarnaPower, Integer> powers)
    {
        Map<String, Integer> previousPowers = player.getAttachedOrElse(IncarnaAttachments.ACTIVE_POWERS, Map.of()), activePowers = new HashMap<>();
        IncarnaPowers.POWER_NAMES.forEach((name, power) ->
        {
            int level = powers.getOrDefault(power, 0);
            if (level > 0) {activePowers.put(name, level);}
            if (level < previousPowers.getOrDefault(name, 0)) {power.onRemovedFromPlayer(player);}
        });
        if (!activePowers.equals(previousPowers)) {player.setAttached(IncarnaAttachments.ACTIVE_POWERS, Map.copyOf(activePowers));}
    }

    public static void removeModifiersOnPlayerChangeTeamOrSpecies(ServerPlayer player, IncarnaChoice previousChoice)
    {
        for (IncarnaPower power : previousChoice.powers())
        {
            power.onRemovedFromPlayer(player);
        }
    }

    public static void resetPlayerProgress(ServerPlayer player)
    {
        player.setAttached(IncarnaAttachments.PLAYER_PROGRESS, PlayerProgress.NEW);
        player.removeAttached(IncarnaAttachments.VISITED_BIOMES);
    }

    public static void resetPlayerChoices(Player player)
    {
        resetPlayerTeam(player);
        resetPlayerSpecies(player);
    }

    public static void resetPlayerTeam(Player player)
    {
        IncarnaTeam previousTeam = IncarnaTeams.TEAM_NAMES.get(player.getEntityData().get(IncarnaTrackedData.TEAM));
        player.getEntityData().set(IncarnaTrackedData.TEAM, IncarnaTeams.DEFAULT.name());
        PlayerHelper.onPlayerChangeTeamOrSpecies(player, previousTeam, IncarnaTeams.DEFAULT);
    }

    public static void resetPlayerSpecies(Player player)
    {
        IncarnaSpecie previousSpecies = IncarnaSpecies.SPECIES_NAMES.get(player.getEntityData().get(IncarnaTrackedData.SPECIES));
        player.getEntityData().set(IncarnaTrackedData.SPECIES, IncarnaSpecies.DEFAULT.name());
        PlayerHelper.onPlayerChangeTeamOrSpecies(player, previousSpecies, IncarnaSpecies.DEFAULT);
    }
}
