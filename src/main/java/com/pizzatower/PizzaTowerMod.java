package com.pizzatower;

import com.pizzatower.network.PTPackets;
import com.pizzatower.server.PTServerEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(PizzaTowerMod.MODID)
public class PizzaTowerMod {
    public static final String MODID = "pizzatower";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public PizzaTowerMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, PTConfig.SPEC);
        PTAttachments.TYPES.register(modBus);
        modBus.addListener(PTPackets::register);
        NeoForge.EVENT_BUS.register(new PTServerEvents());
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.pizzatower.client.PTClientSetup.init(modBus);
        }
        LOGGER.info("Peppino is stretching his legs.");
    }
}
