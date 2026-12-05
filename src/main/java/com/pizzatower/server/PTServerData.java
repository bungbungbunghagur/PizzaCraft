package com.pizzatower.server;

import com.pizzatower.physics.PTState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PTServerData {
    private static final Map<UUID, PTServerData> DATA = new HashMap<>();

    public static PTServerData get(ServerPlayer player) {
        return DATA.computeIfAbsent(player.getUUID(), id -> new PTServerData());
    }

    public static void remove(ServerPlayer player) {
        DATA.remove(player.getUUID());
    }

    public boolean handshaken;
    public boolean enabled = true;
    public PTState state = PTState.NORMAL;
    public double speed;
    public int combo;
    public int comboTicks;
    public boolean superReady;

    public int grabbedId = -1;
    public boolean piledriving;
    public long parryUntil = -1L;
    public long parryFlash;
    public Vec3 lastPos;
    public int syncTicks;
    public int stateAge;
    public int contactCooldown;
    public int thrownCooldown;

    public boolean isParrying(long gameTime) {
        return parryUntil >= gameTime;
    }

    public void addCombo(int amount) {
        combo += amount;
        comboTicks = 120;
        if (combo >= 10) {
            superReady = true;
        }
    }

    public void clearCombo() {
        combo = 0;
        comboTicks = 0;
        superReady = false;
    }
}
