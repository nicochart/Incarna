package fr.factionbedrock.incarna.power.composed;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.power.PowerCooldown;
import fr.factionbedrock.incarna.power.composed.effect.EffectType;
import fr.factionbedrock.incarna.registry.IncarnaAttachments;
import fr.factionbedrock.incarna.registry.IncarnaPowerEffects;
import fr.factionbedrock.incarna.registry.IncarnaPowerInstants;
import fr.factionbedrock.incarna.tree.MutationTree;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

//What the composed powers are doing to a player, on the server. It isn't saved : everything but the cooldowns starts again when the player comes back
public class PlayerComposedPowers
{
    private static boolean areEffectsRunning = false; //what an effect does never makes another power work, otherwise two powers could answer each other forever

    private final ServerPlayer player;
    private final List<RunningPower> powers = new ArrayList<>();
    private final Map<Identifier, TimedEffect> timedEffects = new LinkedHashMap<>();
    private final Map<PowerPart, Boolean> slowConditions = new HashMap<>(); //results of the conditions that aren't tested every tick
    private final List<WaitingEffect> waitingEffects = new ArrayList<>();
    @Nullable private MutationTree tree;
    private Map<Integer, Integer> groups = Map.of();

    private PlayerComposedPowers(ServerPlayer player) {this.player = player;}

    //the game creates a new player after a death, or on the way back from the End : everything starts again
    public static PlayerComposedPowers of(ServerPlayer player)
    {
        PlayerComposedPowers composedPowers = player.getAttached(IncarnaAttachments.COMPOSED_POWERS);
        if (composedPowers == null || composedPowers.player != player)
        {
            composedPowers = new PlayerComposedPowers(player);
            player.setAttached(IncarnaAttachments.COMPOSED_POWERS, composedPowers);
        }
        return composedPowers;
    }

    public void tick()
    {
        boolean isBack = tree == null;
        this.updatePowers();
        this.stopTimedEffects();
        if (player.isAlive() && !player.isSpectator())
        {
            this.runWaitingEffects();
            powers.forEach(this::updateState);
        }
        else
        {
            waitingEffects.clear();
            for (RunningPower power : powers)
            {
                power.isActive = false;
                this.changeLastingEffects(power, List.of());
            }
        }
        this.updateCancelledActions();
        this.updateHealth(isBack);
    }

    //see IncarnaAttachments.HEALTH
    private void updateHealth(boolean isBack)
    {
        float health = player.getAttachedOrElse(IncarnaAttachments.HEALTH, 0.0F);
        if (isBack && player.isAlive() && health > player.getHealth()) {player.setHealth(health);}
        if (health != player.getHealth()) {player.setAttached(IncarnaAttachments.HEALTH, player.getHealth());}
    }

    //a group can be gained or lost, and a power can be changed by the creator of the tree
    private void updatePowers()
    {
        MutationTree newTree = PlayerHelper.getMutationTree(player);
        Map<Integer, Integer> newGroups = PlayerHelper.getPlayerProgress(player).groups();
        if (newTree == tree && newGroups.equals(groups)) {return;}
        this.tree = newTree;
        this.groups = newGroups;

        List<RunningPower> newPowers = new ArrayList<>();
        for (ComposedPower power : PlayerHelper.getComposedPowersFrom(player))
        {
            newPowers.add(powers.stream().filter(running -> running.power.equals(power)).findFirst().orElseGet(() -> new RunningPower(power)));
        }

        powers.stream().filter(power -> !newPowers.contains(power)).forEach(power -> this.changeLastingEffects(power, List.of()));
        powers.clear();
        powers.addAll(newPowers);
        slowConditions.clear();
    }

    private void updateState(RunningPower running)
    {
        ComposedPower power = running.power;
        boolean wasActive = running.isActive;
        running.isActive = power.isAlways() || power.lines().stream().anyMatch(line -> ComposedPower.getInstant(line) == null && this.areTrue(line));

        boolean mustRepeat = power.getRepeatDelay() > 0 && player.tickCount >= running.nextDraw;
        if (!running.isActive) {this.changeLastingEffects(running, List.of());}
        else if (!wasActive || mustRepeat)
        {
            running.nextDraw = player.tickCount + ComposedPower.toTicks(power.getRepeatDelay());
            List<IdentifiedEffect> effects = running.draw(player.getRandom());
            this.changeLastingEffects(running, effects.stream().filter(effect -> effect.type().isLasting(effect.part())).toList());
            effects.stream().filter(effect -> !effect.type().isLasting(effect.part())).forEach(effect -> waitingEffects.add(new WaitingEffect(effect, InstantInfo.NOTHING)));
        }
        running.lastingEffects.forEach(effect -> effect.type().keep(player, effect.part(), effect.id()));
    }

    //everything but the instant itself
    private boolean areTrue(List<PowerPart> line)
    {
        for (PowerPart part : line)
        {
            if (part.type() instanceof ConditionType condition && !this.isTrue(condition, part)) {return false;}
        }
        return true;
    }

    private boolean isTrue(ConditionType condition, PowerPart part)
    {
        if (condition.getDelay() == 1) {return condition.test(player, part);}
        if (player.tickCount % condition.getDelay() == 0 || !slowConditions.containsKey(part)) {slowConditions.put(part, condition.test(player, part));}
        return slowConditions.get(part);
    }

    //two powers can give the same status effect : when one of them stops, the other ones start again
    private void changeLastingEffects(RunningPower running, List<IdentifiedEffect> newEffects)
    {
        List<IdentifiedEffect> previousEffects = running.lastingEffects;
        if (newEffects.equals(previousEffects)) {return;}
        running.lastingEffects = newEffects;
        previousEffects.stream().filter(effect -> !newEffects.contains(effect)).forEach(effect -> effect.type().stop(player, effect.part(), effect.id()));
        powers.forEach(power -> power.lastingEffects.forEach(effect -> effect.type().start(player, effect.part(), effect.id())));
        timedEffects.forEach((id, effect) -> effect.type().start(player, effect.part(), id));
    }

    //for a lasting effect that comes from an instant
    public void keepFor(PowerPart part, Identifier id, int ticks)
    {
        timedEffects.put(id, new TimedEffect(part, player.tickCount + ticks));
        ((EffectType) part.type()).start(player, part, id);
    }

    private void stopTimedEffects()
    {
        for (Iterator<Map.Entry<Identifier, TimedEffect>> iterator = timedEffects.entrySet().iterator(); iterator.hasNext();)
        {
            Map.Entry<Identifier, TimedEffect> entry = iterator.next();
            boolean isPowerLost = powers.stream().noneMatch(power -> power.owns(entry.getKey()));
            if (player.isAlive() && !isPowerLost && player.tickCount < entry.getValue().end()) {continue;}
            iterator.remove();
            entry.getValue().type().stop(player, entry.getValue().part(), entry.getKey());
        }
    }

    //the effects of an instant wait for the next tick : the player must not be teleported in the middle of a fight
    private void runWaitingEffects()
    {
        if (waitingEffects.isEmpty()) {return;}
        List<WaitingEffect> effects = List.copyOf(waitingEffects);
        waitingEffects.clear();
        areEffectsRunning = true;
        try {effects.forEach(waiting -> waiting.effect().type().run(player, waiting.effect().part(), waiting.info(), waiting.effect().id()));}
        finally {areEffectsRunning = false;}
    }

    public static void happen(ServerPlayer player, InstantType type, InstantInfo info) {happen(player, type, info, power -> true);}

    //Something has happened. Returns true if one of these powers answers.
    //The powers that can cancel have already answered, in isPrevented
    public static boolean happen(ServerPlayer player, InstantType type, InstantInfo info, Predicate<ComposedPower> filter)
    {
        if (areEffectsRunning || player.isSpectator()) {return false;}
        PlayerComposedPowers composedPowers = of(player);
        boolean hasAnswer = false;
        for (RunningPower power : composedPowers.powers)
        {
            if (type.isCancellable() && power.power.cancels() || !filter.test(power.power) || !power.isReady(player) || !composedPowers.isConcerned(power, type, info)) {continue;}
            composedPowers.answer(power, info);
            hasAnswer = true;
        }
        return hasAnswer;
    }

    //something is about to happen. Returns true if a power cancels it
    public static boolean isPrevented(ServerPlayer player, InstantType type, InstantInfo info)
    {
        if (areEffectsRunning || player.isSpectator()) {return false;}
        PlayerComposedPowers composedPowers = of(player);
        boolean isPrevented = false;
        for (RunningPower power : composedPowers.powers)
        {
            if (!power.power.cancels() || !composedPowers.isConcerned(power, type, info)) {continue;}
            boolean isSameAttempt = power.attemptType == type && player.tickCount < power.attemptEnd;
            if (!isSameAttempt && !power.isReady(player)) {continue;}
            if (!isSameAttempt) {power.isAttemptCancelled = composedPowers.answer(power, info).stream().anyMatch(effect -> effect.type() == IncarnaPowerEffects.CANCEL);}
            if (!isSameAttempt || type.isHeld()) {power.attemptEnd = player.tickCount + type.getAttemptDelay();}
            power.attemptType = type;
            isPrevented |= power.isAttemptCancelled;
        }
        return isPrevented;
    }

    private boolean isConcerned(RunningPower running, InstantType type, InstantInfo info)
    {
        return running.power.lines().stream().anyMatch(line ->
        {
            PowerPart instant = ComposedPower.getInstant(line);
            return instant != null && instant.type() == type && type.matches(instant, info) && this.areTrue(line);
        });
    }

    private List<IdentifiedEffect> answer(RunningPower running, InstantInfo info)
    {
        PowerCooldown.start(player, running.power);
        List<IdentifiedEffect> effects = running.draw(player.getRandom());
        effects.forEach(effect -> waitingEffects.add(new WaitingEffect(effect, info)));
        return effects;
    }

    private void updateCancelledActions()
    {
        List<CancelledAction> actions = new ArrayList<>();
        for (RunningPower running : powers)
        {
            if (!running.power.cancels() || !running.isReady(player) || !player.isAlive()) {continue;}
            boolean isCertain = running.power.cooldown() == 0 && !running.power.hasChances() && running.power.getEffects().size() == 1;
            running.power.lines().stream().filter(line -> ComposedPower.getInstant(line) != null && this.areTrue(line)).map(ComposedPower::getInstant)
                    .filter(instant -> IncarnaPowerInstants.STARTED_BY_CLIENT.contains(instant.type())).forEach(instant -> actions.add(new CancelledAction(instant, isCertain)));
        }
        if (!actions.equals(player.getAttachedOrElse(IncarnaAttachments.CANCELLED_ACTIONS, List.of()))) {player.setAttached(IncarnaAttachments.CANCELLED_ACTIONS, List.copyOf(actions));}
    }

    private record IdentifiedEffect(PowerPart part, Identifier id) {public EffectType type() {return (EffectType) part.type();}}
    private record WaitingEffect(IdentifiedEffect effect, InstantInfo info) {}
    private record TimedEffect(PowerPart part, int end) {public EffectType type() {return (EffectType) part.type();}}

    private static class RunningPower
    {
        private final ComposedPower power;
        private boolean isActive = false;
        private List<IdentifiedEffect> lastingEffects = List.of();
        private int nextDraw = 0;
        @Nullable private InstantType attemptType;
        private int attemptEnd = 0;
        private boolean isAttemptCancelled = false;

        private RunningPower(ComposedPower power) {this.power = power;}

        private boolean isReady(ServerPlayer player) {return PowerCooldown.of(player, power).isOver();}
        private Identifier createId(String effect) {return Incarna.id("composed/" + power.id() + "/" + effect);}
        private boolean owns(Identifier effectId) {return effectId.getPath().startsWith("composed/" + power.id() + "/");}

        //one of the outcomes. If the chances don't add up to 100, nothing may happen
        private List<IdentifiedEffect> draw(RandomSource random)
        {
            double draw = random.nextDouble() * 100;
            for (int i = 0; i < power.outcomes().size(); i++)
            {
                draw -= power.outcomes().get(i).chance();
                if (draw >= 0) {continue;}

                List<IdentifiedEffect> effects = new ArrayList<>();
                for (PowerPart part : power.outcomes().get(i).effects()) {effects.add(new IdentifiedEffect(part, this.createId(i + "/" + effects.size())));}
                return effects;
            }
            return List.of();
        }
    }
}
