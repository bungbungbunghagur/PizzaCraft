package com.pizzatower.physics;

import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player client physics data. This is the ported equivalent of the variables in
 * obj_player's Create event: hsp/vsp/movespeed, state timers, input buffers and the
 * taunt/parry window.
 */
public final class PTData {
    private static final Map<UUID, PTData> DATA = new HashMap<>();

    public static PTData get(Player player) {
        return DATA.computeIfAbsent(player.getUUID(), id -> new PTData());
    }

    public static PTData peek(Player player) {
        return DATA.get(player.getUUID());
    }

    public static void remove(Player player) {
        DATA.remove(player.getUUID());
    }

    public PTState state = PTState.NORMAL;
    public PTState prevState = PTState.NORMAL;
    public int stateTicks;
    public int totalTicks;

    /** Horizontal speed in blocks/tick, following the original movespeed variable. */
    public double speed;
    /** Heading in radians, dx = sin(heading), dz = cos(heading). */
    public double heading;
    /** Vertical speed in blocks/tick (Minecraft convention: positive is up). */
    public double vsp;
    public int machTier = 1;
    public boolean momentum;
    public boolean grounded = true;
    public boolean wasGrounded = true;

    // Input buffers (Pizza Tower buffers every action for a few frames)
    public int jumpBuf;
    public int grabBuf;
    public int dashBuf;
    public int tauntBuf;
    public boolean prevJump;
    public boolean prevGrab;
    public boolean prevDash;
    public boolean prevTaunt;
    public boolean prevSneak;
    public boolean jumpCut;
    public int coyote;
    public int jumpHeldTicks;

    // Wall contact, filled from the result of the last collision
    public int wallTicks;
    public double wallNx;
    public double wallNz;
    public double climbSpeed;

    // Action timers
    public int sjumpCharge;
    public int slamTicks;
    public int slamFall;
    public int rollTicks;
    public int bumpTicks;
    public int tauntTicks;
    public int parryTicks;
    public int whiffTicks;
    public int throwTicks;
    public int landingTicks;
    public int mach4Ticks;
    public int wallClimbTicks;
    public boolean piledriving;
    public int jumpFromWallTicks;
    public int uppercutTicks;

    // Synced from the server
    public int combo;
    public int comboTicks;
    public boolean superReady;
    public int grabbedId = -1;
    public boolean holding;
    public boolean parriedThisTick;

    public void resetPhysics() {
        speed = 0.0D;
        vsp = 0.0D;
        momentum = false;
        jumpCut = false;
        wallTicks = 0;
        climbSpeed = 0.0D;
        sjumpCharge = 0;
        slamTicks = 0;
        rollTicks = 0;
        bumpTicks = 0;
        tauntTicks = 0;
        parryTicks = 0;
        whiffTicks = 0;
        throwTicks = 0;
        landingTicks = 0;
        mach4Ticks = 0;
        piledriving = false;
        grounded = true;
        state = PTState.NORMAL;
        stateTicks = 0;
    }

    public void setState(PTState newState) {
        if (state != newState) {
            prevState = state;
            state = newState;
            stateTicks = 0;
        }
    }

    public void setState(PTState newState, boolean force) {
        if (force || state != newState) {
            prevState = state;
            state = newState;
            stateTicks = 0;
        }
    }
}
