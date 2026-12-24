package me.barbieloth.silentwars;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

@Mod(SilentWars.MODID)
public class SilentWars {
    public static final String MODID = "silentwars";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SilentWars(IEventBus modEventBus, ModContainer modContainer) {
    }
}
