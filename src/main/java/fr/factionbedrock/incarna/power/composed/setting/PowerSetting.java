package fr.factionbedrock.incarna.power.composed.setting;

import com.mojang.serialization.Codec;

//what the creator chooses for a part of a power : items, a number, a colour...
public abstract class PowerSetting<T>
{
    private final String name;
    private final Codec<T> codec;
    private final T defaultValue;

    protected PowerSetting(String name, Codec<T> codec, T defaultValue)
    {
        this.name = name;
        this.codec = codec;
        this.defaultValue = defaultValue;
    }

    public String getName() {return name;}
    public Codec<T> getCodec() {return codec;}
    public T getDefaultValue() {return defaultValue;}

    //puts a value back within the limits
    public T clean(T value) {return value;}

    //false if nothing works before something is chosen
    public boolean isFilled(T value) {return true;}
}
