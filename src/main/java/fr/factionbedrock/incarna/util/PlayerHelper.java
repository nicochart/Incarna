package fr.factionbedrock.incarna.util;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.choice.IncarnaChoice;
import fr.factionbedrock.incarna.choice.IncarnaSpecie;
import fr.factionbedrock.incarna.choice.IncarnaTeam;
import fr.factionbedrock.incarna.config.ServerLoadedConfig;
import fr.factionbedrock.incarna.power.IncarnaPower;
import fr.factionbedrock.incarna.power.PlayerAbility;
import fr.factionbedrock.incarna.power.PowerCooldown;
import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.InstantInfo;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.packet.MutationChoiceC2SData;
import fr.factionbedrock.incarna.registry.*;
import fr.factionbedrock.incarna.tree.*;
import java.util.*;
import java.util.stream.Collectors;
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
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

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

    //the species, then each mutation that has a power for the ability key
    public static List<PlayerAbility> getAbilities(Player player)
    {
        List<PlayerAbility> abilities = new ArrayList<>();
        IncarnaSpecie playerSpecies = getPlayerSpecies(player);
        if (playerSpecies.hasAbility()) {abilities.add(PlayerAbility.of(playerSpecies));}

        MutationTree tree = getMutationTree(player);
        Map<Integer, Integer> mutations = getPlayerProgress(player).getMutations(tree);
        tree.mutations().stream().filter(mutation -> mutations.containsKey(mutation.id())).map(mutation -> PlayerAbility.of(tree, mutation, mutations.get(mutation.id()))).forEach(abilities::add);
        abilities.removeIf(Objects::isNull);
        return abilities;
    }

    //the first one if the player hasn't chosen, or doesn't have it anymore. Null if there is none
    @Nullable public static PlayerAbility getChosenAbility(Player player) {return getChosenAbility(player, getAbilities(player));}

    @Nullable public static PlayerAbility getChosenAbility(Player player, List<PlayerAbility> abilities)
    {
        int chosenId = player.getAttachedOrElse(IncarnaAttachments.CHOSEN_ABILITY, 0);
        return abilities.stream().filter(ability -> ability.id() == chosenId).findFirst().orElse(abilities.isEmpty() ? null : abilities.getFirst());
    }

    public static boolean canUseAbility(Player player)
    {
        PlayerAbility ability = getChosenAbility(player);
        return ability != null && player.isAlive() && !player.isSpectator() && ability.getCooldown(player).isOver();
    }

    public static void onPlayerUseAbility(ServerPlayer player)
    {
        PlayerAbility ability = getChosenAbility(player);
        player.setAttached(IncarnaAttachments.CHOSEN_ABILITY, ability.id()); //another ability won't take its place
        ability.powers().forEach(power ->
        {
            power.tryTick(player, ability.level());
            PowerCooldown.start(player, power);
        });
        if (ability.mutation() == null) {IncarnaHelper.runFunction(player, "ability/" + getPlayerSpecies(player).name());}

        boolean hasAnswer = PlayerComposedPowers.happen(player, IncarnaPowerInstants.ABILITY, InstantInfo.NOTHING, ability.composedPowers()::contains);
        if (ability.powers().isEmpty() && !hasAnswer) {player.sendOverlayMessage(Component.translatable("message." + Incarna.MOD_ID + ".ability_conditions"));}
    }

    public static boolean hasMutation(Player player, int mutationId)
    {
        PlayerProgress progress = getPlayerProgress(player);
        return getMutationTree(player).getGroupsWith(mutationId).stream().anyMatch(progress::owns);
    }

    //power -> level. The level is the rank of the group that gives it, and always 1 for the team and the species
    public static Map<IncarnaPower, Integer> getAllPowersFrom(Player player)
    {
        IncarnaTeam playerTeam = getPlayerTeam(player);
        IncarnaSpecie playerSpecies = getPlayerSpecies(player);

        Map<IncarnaPower, Integer> powers = new LinkedHashMap<>();
        playerTeam.powers().forEach(power -> powers.put(power, 1));
        playerSpecies.powers().forEach(power -> powers.put(power, 1));

        PlayerProgress progress = getPlayerProgress(player);
        if (progress.groups().isEmpty()) {return powers;}
        MutationTree tree = getMutationTree(player);
        progress.getMutations(tree).forEach((id, rank) -> tree.getMutation(id).powers().stream().map(IncarnaPowers.POWER_NAMES::get).filter(Objects::nonNull).forEach(power -> powers.merge(power, rank, Math::max)));
        return powers;
    }

    //the powers composed in the game, from the mutations only. A power that comes from several mutations only counts once
    public static List<ComposedPower> getComposedPowersFrom(Player player)
    {
        MutationTree tree = getMutationTree(player);
        Set<Integer> powerIds = getPlayerProgress(player).getMutations(tree).keySet().stream().flatMap(id -> tree.getMutation(id).composedPowers().stream()).collect(Collectors.toSet());
        return tree.composedPowers().stream().filter(power -> powerIds.contains(power.id()) && power.isComplete()).toList();
    }

    //a group can be lost, or changed by the creator of the tree while the player is away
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
        player.removeAttached(IncarnaAttachments.POWER_USES);
        player.removeAttached(IncarnaAttachments.CHOSEN_ABILITY);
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
