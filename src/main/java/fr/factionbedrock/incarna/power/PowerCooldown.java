package fr.factionbedrock.incarna.power;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.registry.IncarnaAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

//What a player must still wait before using a power again, in ticks.
//Only the time of the last use is saved : if the creator of the tree changes a cooldown, it counts at once
public record PowerCooldown(int left, int total)
{
    public static final PowerCooldown NONE = new PowerCooldown(0, 0);
    private static final int CLOCK_DELAY = 100; //the clock of the client can be a bit late
    private static final int MAX_TOTAL = ComposedPower.toTicks(ComposedPower.COOLDOWN.getMax());

    public boolean isOver() {return left == 0;}

    public static PowerCooldown of(Player player, ComposedPower power)
    {
        Long lastUse = player.getAttachedOrElse(IncarnaAttachments.POWER_USES, Map.of()).get(getKey(power));
        if (lastUse == null) {return NONE;}
        int total = ComposedPower.toTicks(power.cooldown());
        long left = lastUse + total - player.level().getGameTime();
        boolean isFromAnotherWorld = left > total + CLOCK_DELAY;
        return left <= 0 || isFromAnotherWorld ? NONE : new PowerCooldown((int) Math.min(left, total), total);
    }

    public static void start(ServerPlayer player, ComposedPower power)
    {
        if (power.cooldown() == 0) {return;}
        long time = player.level().getGameTime();
        Map<String, Long> uses = new HashMap<>(player.getAttachedOrElse(IncarnaAttachments.POWER_USES, Map.of()));
        uses.values().removeIf(lastUse -> lastUse + MAX_TOTAL < time);
        uses.put(getKey(power), time);
        player.setAttached(IncarnaAttachments.POWER_USES, Map.copyOf(uses));
    }

    private static String getKey(ComposedPower power) {return String.valueOf(power.id());}
}
