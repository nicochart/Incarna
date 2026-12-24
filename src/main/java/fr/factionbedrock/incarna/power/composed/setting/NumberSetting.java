package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import net.minecraft.util.Mth;

public class NumberSetting extends PowerSetting<Double>
{
    private final double min, max;
    private final int decimals;

    //whole numbers only
    public NumberSetting(String name, int defaultValue, int min, int max) {this(name, defaultValue, min, max, 0);}

    public NumberSetting(String name, double defaultValue, double min, double max, int decimals)
    {
        super(name, Codec.DOUBLE, defaultValue);
        this.min = min;
        this.max = max;
        this.decimals = decimals;
    }

    public double getMin() {return min;}
    public double getMax() {return max;}
    public int getDecimals() {return decimals;}

    @Override public Double clean(Double value) {return clean(value, min, max, decimals);}

    public static double clean(double value, double min, double max, int decimals)
    {
        double scale = Math.pow(10, decimals);
        return Double.isFinite(value) ? Mth.clamp(Math.round(value * scale) / scale, min, max) : min;
    }

    public int getInt(PowerPart part) {return part.get(this).intValue();}
    public float getFloat(PowerPart part) {return part.get(this).floatValue();}
    public int getTicks(PowerPart part) {return (int) Math.round(part.get(this) * 20);}
}
