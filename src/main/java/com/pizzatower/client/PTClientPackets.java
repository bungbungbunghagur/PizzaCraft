package com.pizzatower.client;

import com.pizzatower.network.PTPackets;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Client-only half of the payload registration. Loaded only on the physical client.
 */
public final class PTClientPackets {
    private PTClientPackets() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(PTPackets.S2CSync.TYPE, PTPackets.S2CSync.CODEC, PTClientPackets::handleSync);
        registrar.playToClient(PTPackets.S2CFx.TYPE, PTPackets.S2CFx.CODEC, PTClientPackets::handleFx);
    }

    private static void handleSync(PTPackets.S2CSync msg, IPayloadContext ctx) {
        PTClientState.accept(msg.combo(), msg.comboTicks(), msg.superReady(), msg.grabbedId());
    }

    private static void handleFx(PTPackets.S2CFx msg, IPayloadContext ctx) {
        PTClientEvents.onFx(msg.fxType(), msg.x(), msg.y(), msg.z());
    }
}
