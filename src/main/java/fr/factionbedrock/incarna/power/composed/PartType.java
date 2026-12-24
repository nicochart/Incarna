package fr.factionbedrock.incarna.power.composed;

import com.mojang.serialization.MapCodec;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;

import java.util.List;
import java.util.Map;

//A part of a composed power : a condition, an instant or an effect. Its settings are chosen in the game
public abstract class PartType
{
    private final List<PowerSetting<?>> settings;
    private final MapCodec<PowerPart> codec = new PowerPartCodec(this);
    private String name = "";
    private String category = "";

    protected PartType(PowerSetting<?> ... settings) {this.settings = List.of(settings);}

    //called when it is registered. category : only to sort the parts in the editor
    public void setName(String category, String name)
    {
        this.category = category;
        this.name = name;
    }

    public String getName() {return name;}
    public String getCategory() {return category;}
    public List<PowerSetting<?>> getSettings() {return settings;}
    public MapCodec<PowerPart> getCodec() {return codec;}

    public PowerPart create() {return new PowerPart(this, false, Map.of());}

    //false for what can be left out : the number of hearts of a teleportation, or the duration of something that lasts as long as the conditions
    public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power) {return true;}
}
