package com.pizzatower.physics;

/**
 * The complete Peppino state set. Every state from the Pizza Tower player object that
 * matters for movement and actions is represented here.
 */
public enum PTState {
    IDLE,
    NORMAL,
    CROUCH,
    CROUCH_JUMP,
    JUMP,
    MACH,
    SKID,
    ROLL,
    DIVE,
    SLAM,
    SLAM_LAND,
    UPPERCUT,
    CLIMB,
    SJUMP_PREP,
    SJUMP,
    SJUMP_LAND,
    BUMP,
    TAUNT,
    GRAB,
    HOLD,
    THROW,
    PILEDRIVER,
    WALL_CLING,
    GRAB_SLIDE;

    public boolean isMach() {
        return this == MACH || this == SKID;
    }

    public boolean isRolling() {
        return this == ROLL || this == DIVE || this == GRAB_SLIDE;
    }

    public boolean isAirborneAction() {
        return this == JUMP || this == CROUCH_JUMP || this == DIVE || this == SLAM
                || this == SJUMP || this == SJUMP_PREP || this == CLIMB || this == WALL_CLING
                || this == MACH || this == ROLL || this == SKID || this == PILEDRIVER;
    }

    public boolean freezesHorizontal() {
        return this == TAUNT || this == SJUMP || this == SJUMP_LAND || this == BUMP
                || this == THROW || this == SLAM_LAND;
    }

    public boolean canTaunt() {
        return this != TAUNT && this != SJUMP && this != SJUMP_PREP && this != SLAM_LAND
                && this != BUMP && this != PILEDRIVER;
    }
}
