package com.pizzatower;

/**
 * Pizza Tower physics constants, converted from the original GameMaker values.
 *
 * Pizza Tower runs at 60 frames per second and one in-game tile is 64 pixels.
 * Minecraft runs at 20 ticks per second, so:
 *   velocity:     px/frame   -> blocks/tick : value * 3 / 64
 *   acceleration: px/frame^2 -> blocks/tick^2 : value * 9 / 64
 * This keeps jump heights, Mach tiers and gravity feeling identical to the source game.
 */
public final class PTConstants {
    private PTConstants() {
    }

    /** Velocity conversion: pixels per frame -> blocks per tick. */
    public static final double V = 3.0D / 64.0D;
    /** Acceleration conversion: pixels per frame^2 -> blocks per tick^2. */
    public static final double A = 9.0D / 64.0D;

    // Gravity and jumping (Peppino: grav = 0.5, jumpspeed = -11, uppercut = -14)
    public static final double GRAVITY = 0.5D * A;
    public static final double MAX_FALL = 20.0D * V;
    public static final double JUMP = 11.0D * V;
    public static final double CROUCH_JUMP = 8.0D * V;
    public static final double UPPERCUT = 14.0D * V;
    public static final double AIR_UPPERCUT = 10.0D * V;
    public static final double WALL_JUMP_V = 11.0D * V;
    public static final double WALL_JUMP_H = 10.0D * V;

    // Walking (Peppino cycles 6-8, accelerates 0.5 per frame)
    public static final double WALK_MAX = 8.0D * V;
    public static final double WALK_ACCEL = 0.5D * A;
    public static final double WALK_DECEL = 0.1D * A;
    public static final double CROUCH_SPEED = 4.0D * V;

    // Mach Run tiers (6-8, 8-12, 12-16, 16-20)
    public static final double MACH1_MIN = 6.0D * V;
    public static final double MACH2_MIN = 8.0D * V;
    public static final double MACH3_MIN = 12.0D * V;
    public static final double MACH4_MIN = 16.0D * V;
    public static final double MACH_MAX = 20.0D * V;
    public static final double MACH_ACCEL = 0.1D * A;
    public static final double MACH3_ACCEL = 0.025D * A;
    public static final double MACH4_ACCEL = 0.1D * A;
    public static final double SKID_DECEL = 0.4D * A;

    // Roll, dive and bodyslam
    public static final double ROLL_SPEED = 12.0D * V;
    public static final double ROLL_ACCEL = 0.25D * A;
    public static final double DIVE_SPEED = 10.0D * V;
    public static final double DIVE_SLAM = 20.0D * V;
    public static final double SLAM_HOP = 6.0D * V;
    public static final double SLAM_ACCEL = 0.5D * A;

    // Super jump
    public static final double SUPERJUMP_INIT = 12.0D * V;
    public static final double SUPERJUMP_ACCEL = 0.1D * A;
    public static final double SUPERJUMP_CANCEL = 13.0D * V;
    public static final double SUPERJUMP_NUDGE = 2.0D * V;

    // Wall run
    public static final double WALL_ACCEL = 0.15D * A;
    public static final double WALL_MAX = 19.5D * V;

    // Grab slide and thrown bodies
    public static final double GRAB_SLIDE = 12.0D * V;
    public static final double THROW_SPEED = 1.35D;

    // Mach jump keeps its horizontal momentum, so it gets very little air drag.
    public static final double AIR_STEER = 0.12D;
    public static final double SKID_FRICTION = 0.45D;

    public static final int JUMP_BUFFER = 5;
    public static final int ACTION_BUFFER = 5;
    public static final int COYOTE_TICKS = 4;
    public static final int TAUNT_TICKS = 8;
    public static final int ROLL_TICKS = 22;
    public static final int SLAM_LAND_TICKS = 7;
    public static final int BUMP_TICKS = 8;
    public static final int SJUMP_LAND_TICKS = 8;
    public static final int WHIFF_TICKS = 5;
    public static final int THROW_TICKS = 8;
}
