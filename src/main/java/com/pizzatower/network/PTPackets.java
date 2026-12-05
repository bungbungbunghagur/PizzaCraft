package com.pizzatower.network;

import com.pizzatower.PizzaTowerMod;
import com.pizzatower.server.PTServerActions;
import com.pizzatower.server.PTServerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 1.21.1 payload networking. Every message is a {@link CustomPacketPayload} with its own
 * stream codec, registered on the mod event bus for the play phase.
 */
public final class PTPackets {
    private static final String PROTOCOL = "1";

    private PTPackets() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToServer(C2SHandshake.TYPE, C2SHandshake.CODEC, PTPackets::handleHandshake);
        registrar.playToServer(C2SState.TYPE, C2SState.CODEC, PTPackets::handleState);
        registrar.playToServer(C2SAction.TYPE, C2SAction.CODEC, PTPackets::handleAction);
        // Client-bound payloads are only registered on the physical client so the dedicated
        // server never has to load client presentation classes.
        if (FMLEnvironment.dist.isClient()) {
            com.pizzatower.client.PTClientPackets.register(registrar);
        }
    }

    public static void hello() {
        PacketDistributor.sendToServer(new C2SHandshake());
    }

    public static void sendAction(PTAction action) {
        PacketDistributor.sendToServer(new C2SAction(action.ordinal()));
    }

    public static void sendState(com.pizzatower.physics.PTState state, double speed) {
        PacketDistributor.sendToServer(new C2SState((byte) state.ordinal(), (float) speed));
    }

    public static void sync(ServerPlayer player) {
        PTServerData d = PTServerData.get(player);
        PacketDistributor.sendToPlayer(player,
                new S2CSync(d.combo, d.comboTicks, d.superReady, player.getId() == d.grabbedId ? -1 : d.grabbedId));
    }

    public static void fx(ServerPlayer player, byte type, double x, double y, double z) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new S2CFx(type, x, y, z));
    }

    private static void handleHandshake(C2SHandshake msg, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
            PTServerData.get(player).handshaken = true;
            PizzaTowerMod.LOGGER.info("[PT-DEBUG] handshake received from {}", player.getName().getString());
        }
    }

    private static void handleState(C2SState msg, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        PTServerData d = PTServerData.get(player);
        int ord = msg.state() & 0xFF;
        if (ord >= 0 && ord < com.pizzatower.physics.PTState.values().length) {
            d.state = com.pizzatower.physics.PTState.values()[ord];
            d.speed = msg.speed();
            d.stateAge = 0;
        }
    }

    private static void handleAction(C2SAction msg, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        PTAction[] values = PTAction.values();
        if (msg.action() >= 0 && msg.action() < values.length) {
            PTServerActions.handle(player, values[msg.action()]);
        }
    }

    public record C2SHandshake() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<C2SHandshake> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PizzaTowerMod.MODID, "handshake"));
        public static final StreamCodec<FriendlyByteBuf, C2SHandshake> CODEC = StreamCodec.unit(new C2SHandshake());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SState(byte state, float speed) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<C2SState> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PizzaTowerMod.MODID, "state"));
        public static final StreamCodec<FriendlyByteBuf, C2SState> CODEC = StreamCodec.of(
                (buf, msg) -> {
                    buf.writeByte(msg.state());
                    buf.writeFloat(msg.speed());
                },
                buf -> new C2SState(buf.readByte(), buf.readFloat()));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SAction(int action) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<C2SAction> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PizzaTowerMod.MODID, "action"));
        public static final StreamCodec<FriendlyByteBuf, C2SAction> CODEC = StreamCodec.of(
                (buf, msg) -> buf.writeByte(msg.action()),
                buf -> new C2SAction(buf.readByte() & 0xFF));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CSync(int combo, int comboTicks, boolean superReady, int grabbedId) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<S2CSync> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PizzaTowerMod.MODID, "sync"));
        public static final StreamCodec<FriendlyByteBuf, S2CSync> CODEC = StreamCodec.of(
                (buf, msg) -> {
                    buf.writeVarInt(msg.combo());
                    buf.writeVarInt(msg.comboTicks());
                    buf.writeBoolean(msg.superReady());
                    buf.writeVarInt(msg.grabbedId() + 1);
                },
                buf -> new S2CSync(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt() - 1));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CFx(byte fxType, double x, double y, double z) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<S2CFx> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PizzaTowerMod.MODID, "fx"));
        public static final StreamCodec<FriendlyByteBuf, S2CFx> CODEC = StreamCodec.of(
                (buf, msg) -> {
                    buf.writeByte(msg.fxType());
                    buf.writeDouble(msg.x());
                    buf.writeDouble(msg.y());
                    buf.writeDouble(msg.z());
                },
                buf -> new S2CFx(buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble()));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
