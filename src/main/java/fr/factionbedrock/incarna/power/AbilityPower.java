package fr.factionbedrock.incarna.power;

import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

public abstract class AbilityPower extends IncarnaPower
{
    public static final int COOLDOWN = 600; //in ticks

    private final Item icon;
    private final Function<ServerPlayer, Boolean> condition;

    //icon : for the ability of a species. A mutation has its own one
    public AbilityPower(Item icon, Function<ServerPlayer, Boolean> canTick)
    {
        super();
        this.icon = icon;
        this.condition = canTick;
    }

    public Item getIcon() {return this.icon;}

    @Override public void onRemovedFromPlayer(Player player) {}

    public void tryTick(ServerPlayer player, int level)
    {
        if (condition.apply(player)) {this.tick(player, level);}
    }

    protected abstract void tick(ServerPlayer player, int level);
}
