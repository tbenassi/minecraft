package github.tbenassi.devauth.config;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

@Config(name = "devauth")
public class DevAuthConfig implements ConfigData {

    @Comment("Minecraft Access Token")
    public String minecraftAccessToken = "";

    /**
     * Registers and prepares a new configuration instance.
     *
     * @return registered config holder
     * @see AutoConfig#register
     */
    public static ConfigHolder<DevAuthConfig> init()
    {
        return AutoConfig.register(DevAuthConfig.class, JanksonConfigSerializer::new);
    }
}
