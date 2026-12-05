package com.pizzatower.client;

import com.pizzatower.PizzaTowerMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

public final class PTClientSetup {
    private PTClientSetup() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(PTKeys::register);
        NeoForge.EVENT_BUS.register(PTClientEvents.class);
        PizzaTowerMod.LOGGER.info("Peppino client initialized. Dash: Ctrl, Grab: R, Taunt: V, Toggle: P");
    }
}
