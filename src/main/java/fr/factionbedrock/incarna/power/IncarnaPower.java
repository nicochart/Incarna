package fr.factionbedrock.incarna.power;

import net.minecraft.world.entity.player.Player;

public abstract class IncarnaPower
{
    private boolean hasRanks = false;

    public IncarnaPower() {}

    public abstract void onRemovedFromPlayer(Player player);

    //true if the power gets stronger with its level
    public IncarnaPower hasRanks(boolean hasRanks) {this.hasRanks = hasRanks; return this;}
    public boolean hasRanks() {return this.hasRanks;}
}
