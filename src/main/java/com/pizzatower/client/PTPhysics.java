package com.pizzatower.client;

import com.pizzatower.PTConfig;
import com.pizzatower.PTConstants;
import com.pizzatower.network.PTAction;
import com.pizzatower.network.PTPackets;
import com.pizzatower.physics.PTData;
import com.pizzatower.physics.PTState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Peppino movement engine.
 *
 * Everything here is the direct port of Peppino's player states from Pizza Tower:
 * normal walk, Mach 1-4 with drift and skid, long jump, high jump, super jump and
 * shoulder-bash cancel, roll, dive, dive drop, bodyslam, uppercut, wall run/climb,
 * wall jump, grab slide, grab walk, throws, piledriver, taunt, parry, super taunt,
 * bump and the grab/carry state.
 */
public final class PTPhysics {
    private PTPhysics() {
    }

    /** Called from the LivingEntity travel mixin. Returns true when vanilla travel must be cancelled. */
    public static boolean handleTravel(Player player) {
        if (!(player instanceof LocalPlayer lp)) return false;
        if (!PTClientState.peppinoMode || !PTConfig.ENABLED.get()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != lp || mc.level == null) return false;
        if (lp.isSpectator() || lp.isPassenger() || lp.getAbilities().flying || lp.isFallFlying()
                || lp.isInWater() || lp.isInLava() || lp.onClimbable() || lp.isSleeping()
                || lp.isDeadOrDying()) {
            PTData d = PTData.peek(lp);
            if (d != null) d.resetPhysics();
            return false;
        }
        tick(lp, mc);
        return true;
    }

    private static void tick(LocalPlayer p, Minecraft mc) {
        PTData d = PTData.get(p);
        Input in = new Input(mc, p);
        d.prevState = d.state;
        d.stateTicks++;
        d.totalTicks++;

        d.combo = PTClientState.combo;
        d.comboTicks = PTClientState.comboTicks;
        d.superReady = PTClientState.superReady;
        if (!d.piledriving) {
            d.grabbedId = PTClientState.grabbedId;
            d.holding = d.grabbedId != -1;
        }
        if (PTClientState.parryFlash > 0) PTClientState.parryFlash--;
        if (PTClientState.superTauntFlash > 0) PTClientState.superTauntFlash--;

        if (in.jumpPressed) d.jumpBuf = PTConstants.JUMP_BUFFER;
        if (in.grabPressed) d.grabBuf = PTConstants.ACTION_BUFFER;
        if (in.dashPressed) d.dashBuf = PTConstants.ACTION_BUFFER;
        if (in.tauntPressed) d.tauntBuf = PTConstants.ACTION_BUFFER;
        if (in.dash && in.forward) d.mach4Ticks++;
        else d.mach4Ticks = 0;

        double speed = d.speed;
        double heading = d.heading;
        double vsp = d.vsp;
        boolean onGround = d.grounded;
        boolean canJump = onGround || d.coyote > 0;
        if (onGround) d.coyote = PTConstants.COYOTE_TICKS;
        else if (d.coyote > 0) d.coyote--;

        double want = headingFor(p, in);
        double angle = angleDiff(want, heading);

        // ---------------- TAUNT / PARRY ----------------
        if (d.tauntBuf > 0 && d.state.canTaunt()) {
            d.tauntBuf = 0;
            d.setState(PTState.TAUNT);
            d.tauntTicks = PTConstants.TAUNT_TICKS;
            d.parryTicks = PTConfig.PARRY_WINDOW.get();
            PTClientState.parryFlash = PTConfig.PARRY_WINDOW.get();
            speed = 0.0D;
            if (in.upLook && PTClientState.superReady) {
                PTPackets.sendAction(PTAction.SUPER_TAUNT);
                PTClientState.superReady = false;
                PTClientState.superTauntFlash = 20;
                PTClientState.combo = 0;
                superTauntFx(p);
            } else {
                PTPackets.sendAction(PTAction.TAUNT);
                tauntFx(p);
            }
        }

        // ---------------- GRAB / THROW ----------------
        if (d.grabBuf > 0 && d.state != PTState.TAUNT && d.state != PTState.SJUMP
                && d.state != PTState.SJUMP_PREP && d.state != PTState.SLAM_LAND && d.state != PTState.BUMP) {
            d.grabBuf = 0;
            if (d.holding) {
                d.holding = false;
                d.grabbedId = -1;
                if (in.sneak) {
                    PTPackets.sendAction(PTAction.PILEDRIVER);
                    d.piledriving = true;
                    d.setState(PTState.PILEDRIVER);
                    vsp = -5.0D * PTConstants.V;
                    speed = 0.0D;
                } else {
                    if (in.upLook) PTPackets.sendAction(PTAction.THROW_UP);
                    else if (in.back) PTPackets.sendAction(PTAction.THROW_BACK);
                    else PTPackets.sendAction(PTAction.THROW_FORWARD);
                    d.setState(PTState.THROW);
                    d.throwTicks = PTConstants.THROW_TICKS;
                    speed = Math.min(speed, PTConstants.WALK_MAX);
                }
            } else if (in.upLook) {
                vsp = onGround ? PTConstants.UPPERCUT : PTConstants.AIR_UPPERCUT;
                d.setState(PTState.UPPERCUT);
                d.jumpCut = true;
                d.uppercutTicks = 0;
                PTPackets.sendAction(PTAction.UPPERCUT);
                jumpDust(p);
                p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.6F);
            } else if (in.sneak && onGround) {
                d.setState(PTState.GRAB_SLIDE);
                d.rollTicks = 0;
                speed = PTConstants.GRAB_SLIDE;
                heading = want;
                grabSlideFx(p);
            } else if (d.wallTicks > 0 && !onGround) {
                d.setState(PTState.WALL_CLING);
                speed = 0.0D;
                vsp = 0.0D;
            } else {
                d.setState(PTState.GRAB);
                d.whiffTicks = PTConstants.WHIFF_TICKS;
                PTPackets.sendAction(PTAction.GRAB);
                p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.4F, 1.9F);
            }
        }

        if (d.holding && d.state == PTState.NORMAL) {
            d.setState(PTState.HOLD);
        }

        // ---------------- STATES ----------------
        switch (d.state) {
            case NORMAL -> {
                d.momentum = false;
                if (in.sneak && onGround) {
                    d.setState(PTState.CROUCH);
                    speed = 0.0D;
                } else if (in.dash && (in.hasInput || speed > 0.05D)) {
                    heading = in.hasInput ? want : heading;
                    speed = Math.max(speed, PTConstants.MACH1_MIN);
                    d.machTier = tierFor(speed);
                    d.setState(PTState.MACH);
                    machFx(p, d);
                } else {
                    if (in.hasInput) {
                        if (Math.abs(angleDiff(want, heading)) > 1.7D && speed > 0.12D) speed = 0.0D;
                        heading = want;
                        speed = Math.min(speed + PTConstants.WALK_ACCEL, PTConstants.WALK_MAX);
                    } else {
                        speed = Math.max(0.0D, speed - PTConstants.WALK_ACCEL);
                        if (speed < 0.01D) speed = 0.0D;
                    }
                }
                if (d.jumpBuf > 0 && canJump) {
                    vsp = PTConstants.JUMP;
                    jump(p, d, in.dash || speed > PTConstants.MACH2_MIN);
                }
            }
            case CROUCH -> {
                if (in.hasInput) {
                    heading = want;
                    speed = Math.min(speed + PTConstants.WALK_ACCEL * 0.6D, PTConstants.CROUCH_SPEED);
                } else {
                    speed = 0.0D;
                }
                speed = Math.min(speed, PTConstants.CROUCH_SPEED);
                if (!in.sneak) d.setState(PTState.NORMAL);
                if (d.jumpBuf > 0 && canJump) {
                    vsp = PTConstants.CROUCH_JUMP;
                    d.jumpBuf = 0;
                    d.jumpCut = false;
                    d.setState(PTState.CROUCH_JUMP);
                    jumpDust(p);
                }
                if (d.state == PTState.CROUCH && in.dash && in.hasInput && !in.sneak) {
                    speed = Math.max(speed, PTConstants.MACH1_MIN);
                    d.setState(PTState.MACH);
                }
            }
            case JUMP, CROUCH_JUMP -> {
                if (!in.jump && vsp > 0.0D && !d.jumpCut) {
                    vsp /= 20.0D;
                    d.jumpCut = true;
                }
                if (d.jumpBuf > 0 && d.coyote > 0) {
                    vsp = PTConstants.JUMP;
                    d.jumpBuf = 0;
                    d.coyote = 0;
                    d.jumpCut = false;
                    jumpDust(p);
                }
                if (d.state == PTState.CROUCH_JUMP) {
                    speed = Math.min(speed, PTConstants.CROUCH_SPEED);
                } else if (d.momentum) {
                    if (in.hasInput) heading = rotateToward(heading, want, PTConstants.AIR_STEER);
                    speed = Math.max(speed, PTConstants.MACH1_MIN);
                } else if (in.hasInput) {
                    heading = rotateToward(heading, want, 0.3D);
                    speed = Math.min(speed + PTConstants.WALK_ACCEL * 0.5D, PTConstants.WALK_MAX);
                }
                if (in.sneakPressed) {
                    if (d.momentum || speed > PTConstants.MACH2_MIN) {
                        d.setState(PTState.DIVE);
                        vsp = Math.min(vsp, -PTConstants.DIVE_SPEED);
                        diveFx(p);
                    } else {
                        d.setState(PTState.SLAM);
                        d.slamTicks = 0;
                        d.slamFall = 0;
                        vsp = PTConstants.SLAM_HOP;
                        slamStartFx(p);
                    }
                }
                if (in.dash && d.wallTicks > 0 && speed > PTConstants.MACH1_MIN * 0.8D) {
                    startClimb(d, speed, true);
                }
            }
            case MACH -> {
                boolean forward = in.hasInput && Math.abs(angle) < 1.25D;
                int tier = tierFor(speed);
                if (!in.dash) {
                    d.setState(PTState.SKID);
                    d.momentum = false;
                } else if (in.hasInput && Math.abs(angle) > 2.2D) {
                    d.setState(PTState.SKID);
                } else {
                    if (in.hasInput) {
                        double turn = tier >= 3 ? 0.10D : (tier == 2 ? 0.20D : 0.5D);
                        if (tier == 1 && Math.abs(angle) > 1.0D) {
                            heading = want;
                            speed = PTConstants.MACH1_MIN;
                        } else {
                            heading = rotateToward(heading, want, turn);
                        }
                    }
                    if (onGround) {
                        if (tier >= 4) {
                            speed = Math.min(PTConstants.MACH_MAX, speed + PTConstants.MACH4_ACCEL);
                        } else if (tier == 3) {
                            if (forward) speed = Math.min(PTConstants.MACH_MAX, speed + PTConstants.MACH3_ACCEL);
                        } else {
                            speed = Math.min(PTConstants.MACH_MAX, speed + PTConstants.MACH_ACCEL);
                        }
                    }
                    if (speed >= PTConstants.MACH4_MIN && d.mach4Ticks > 8) {
                        tier = 4;
                    } else if (tier == 4 && d.mach4Ticks <= 8) {
                        tier = 3;
                    }
                }
                d.machTier = tier;
                if (d.jumpBuf > 0 && canJump) {
                    vsp = PTConstants.JUMP;
                    jump(p, d, true);
                }
                if (d.state == PTState.MACH && in.sneak) {
                    if (onGround) {
                        d.setState(PTState.ROLL);
                        d.rollTicks = 0;
                        speed = Math.max(speed, PTConstants.MACH2_MIN);
                    } else {
                        d.setState(PTState.DIVE);
                        vsp = Math.min(vsp, -PTConstants.DIVE_SPEED);
                        diveFx(p);
                    }
                }
                if (d.state == PTState.MACH && in.upLook && onGround && tier >= 3 && !in.jumpPressed) {
                    d.setState(PTState.SJUMP_PREP);
                    d.sjumpCharge = 0;
                    speed = 0.0D;
                    superJumpPrepFx(p);
                }
                if (d.state == PTState.MACH && d.wallTicks > 0 && speed >= PTConstants.MACH1_MIN * 0.85D) {
                    startClimb(d, speed, false);
                }
                machFx(p, d);
            }
            case SKID -> {
                speed -= PTConstants.SKID_DECEL;
                if (in.hasInput) heading = rotateToward(heading, want, 0.15D);
                if (speed <= 0.0D) {
                    speed = 0.0D;
                    if (in.dash) {
                        heading = in.hasInput ? want : heading + Math.PI;
                        speed = PTConstants.MACH3_MIN;
                        d.setState(PTState.MACH);
                    } else {
                        d.setState(PTState.NORMAL);
                    }
                } else if (speed < PTConstants.MACH1_MIN && !in.dash) {
                    d.setState(PTState.NORMAL);
                } else if (in.dash && speed > PTConstants.MACH1_MIN) {
                    d.setState(PTState.MACH);
                }
                if (d.jumpBuf > 0 && onGround) {
                    vsp = PTConstants.JUMP;
                    jump(p, d, true);
                }
                if (d.state == PTState.SKID && in.sneak && onGround) {
                    d.setState(PTState.ROLL);
                    d.rollTicks = 0;
                }
                skidFx(p, speed);
            }
            case ROLL -> {
                d.rollTicks++;
                if (in.sneak) {
                    double target = in.forward ? PTConstants.ROLL_SPEED
                            : (in.back ? 8.0D * PTConstants.V : 10.0D * PTConstants.V);
                    speed = approach(speed, target, PTConstants.ROLL_ACCEL);
                    if (in.hasInput) heading = rotateToward(heading, want, 0.25D);
                } else if (d.rollTicks > 6) {
                    d.setState(speed > PTConstants.WALK_MAX ? PTState.SKID : PTState.NORMAL);
                }
                if (d.rollTicks > PTConstants.ROLL_TICKS) {
                    d.setState(in.dash ? PTState.MACH : PTState.SKID);
                }
                if (d.jumpBuf > 0 && onGround) {
                    vsp = PTConstants.JUMP;
                    jump(p, d, true);
                }
                if (d.state == PTState.ROLL && d.wallTicks > 0) {
                    bump(p, d, speed, vsp);
                    speed = 0.0D;
                    vsp = 3.0D * PTConstants.V;
                }
                rollFx(p, speed);
            }
            case GRAB_SLIDE -> {
                d.rollTicks++;
                if (d.jumpBuf > 0 && onGround) {
                    vsp = PTConstants.JUMP;
                    jump(p, d, true);
                }
                speed = Math.max(0.0D, speed - 0.2D * PTConstants.A);
                if (in.hasInput) heading = rotateToward(heading, want, 0.2D);
                if (speed <= 5.0D * PTConstants.V || d.rollTicks > 40) {
                    d.setState(in.sneak ? PTState.CROUCH : PTState.NORMAL);
                }
                if (d.state == PTState.GRAB_SLIDE && in.dash && in.hasInput) {
                    d.setState(PTState.MACH);
                }
                if (d.state == PTState.GRAB_SLIDE && d.wallTicks > 0) {
                    bump(p, d, speed, vsp);
                    speed = 0.0D;
                }
                rollFx(p, speed);
            }
            case DIVE -> {
                if (vsp > -PTConstants.DIVE_SPEED) vsp = -PTConstants.DIVE_SPEED;
                if (in.hasInput) heading = rotateToward(heading, want, 0.10D);
                speed = Math.max(speed, PTConstants.MACH2_MIN);
                if (d.jumpBuf > 0) {
                    d.jumpBuf = 0;
                    vsp = -PTConstants.DIVE_SLAM;
                    d.jumpCut = true;
                    diveFx(p);
                }
            }
            case SLAM -> {
                d.slamTicks++;
                if (d.slamTicks > 1) {
                    vsp -= PTConstants.SLAM_ACCEL;
                    d.slamFall++;
                }
                if (in.hasInput) heading = rotateToward(heading, want, 0.05D);
                speed = Math.min(speed, PTConstants.CROUCH_SPEED);
                if (vsp < -1.6D) vsp = -1.6D;
                slamFx(p, vsp);
            }
            case UPPERCUT -> {
                d.uppercutTicks++;
                speed = Math.min(speed, 7.0D * PTConstants.V);
                if (in.hasInput) heading = rotateToward(heading, want, 0.12D);
                if ((onGround && d.stateTicks > 2) || d.uppercutTicks > 30) {
                    d.setState(PTState.NORMAL);
                }
            }
            case CLIMB -> {
                d.wallClimbTicks++;
                boolean wall = d.wallTicks > 0 || wallAhead(p, d.wallNx, d.wallNz);
                if (wall) {
                    d.climbSpeed = Math.min(PTConstants.WALL_MAX, d.climbSpeed + PTConstants.WALL_ACCEL);
                    vsp = d.climbSpeed;
                    d.wallTicks = 4;
                    heading = Math.atan2(-d.wallNx, -d.wallNz);
                    speed = 0.0D;
                    climbFx(p);
                } else {
                    speed = Math.max(d.climbSpeed, PTConstants.MACH2_MIN);
                    d.machTier = tierFor(speed);
                    d.setState(PTState.MACH);
                    vsp = 0.15D;
                    heading = Math.atan2(-d.wallNx, -d.wallNz);
                }
                if (d.jumpBuf > 0) {
                    d.jumpBuf = 0;
                    vsp = PTConstants.WALL_JUMP_V;
                    speed = PTConstants.WALL_JUMP_H;
                    heading = Math.atan2(d.wallNx, d.wallNz);
                    d.momentum = true;
                    d.jumpCut = false;
                    d.jumpFromWallTicks = 6;
                    d.setState(PTState.JUMP);
                    wallJumpFx(p);
                }
                if (d.state == PTState.CLIMB && !in.dash) {
                    d.setState(PTState.JUMP);
                    vsp = d.climbSpeed * 0.25D;
                }
            }
            case SJUMP_PREP -> {
                speed = approach(speed, 0.0D, 0.2D);
                if (in.hasInput) heading = want;
                if (d.sjumpCharge < 200) d.sjumpCharge++;
                if (d.grabBuf > 0) {
                    d.grabBuf = 0;
                    d.setState(PTState.MACH);
                    d.machTier = 3;
                    speed = PTConstants.SUPERJUMP_CANCEL;
                    vsp = 4.0D * PTConstants.V;
                }
                if (!in.upLook && d.sjumpCharge > 2) {
                    d.setState(PTState.SJUMP);
                    vsp = PTConstants.SUPERJUMP_INIT;
                    speed = 0.0D;
                    d.jumpBuf = 0;
                    superJumpFx(p);
                }
            }
            case SJUMP -> {
                vsp += PTConstants.SUPERJUMP_ACCEL;
                speed = 0.0D;
                if (d.stateTicks > 120 || p.getY() > 300.0D) {
                    d.setState(PTState.SJUMP_LAND);
                    vsp = 0.0D;
                }
                if (d.grabBuf > 0 || (d.jumpBuf > 0 && in.hasInput)) {
                    d.grabBuf = 0;
                    d.jumpBuf = 0;
                    d.setState(PTState.MACH);
                    d.machTier = 3;
                    speed = PTConstants.SUPERJUMP_CANCEL;
                    heading = in.hasInput ? want : heading;
                    vsp = 4.0D * PTConstants.V;
                    shoulderBashFx(p);
                }
            }
            case SJUMP_LAND -> {
                speed = 0.0D;
                if (d.stateTicks > PTConstants.SJUMP_LAND_TICKS) d.setState(PTState.NORMAL);
            }
            case BUMP -> {
                speed = 0.0D;
                if (d.stateTicks > PTConstants.BUMP_TICKS) d.setState(PTState.NORMAL);
            }
            case TAUNT -> {
                speed = 0.0D;
                if (onGround) vsp = 0.0D;
                if (d.tauntTicks > 0) d.tauntTicks--;
                if (d.tauntTicks <= 0) d.setState(PTState.NORMAL);
            }
            case GRAB -> {
                speed = Math.max(0.0D, speed - PTConstants.WALK_ACCEL);
                if (in.hasInput) heading = rotateToward(heading, want, 0.4D);
                if (d.whiffTicks > 0) d.whiffTicks--;
                if (d.whiffTicks <= 0) d.setState(PTState.NORMAL);
            }
            case HOLD -> {
                if (!d.holding) {
                    d.setState(PTState.NORMAL);
                } else {
                    if (in.hasInput) {
                        heading = want;
                        speed = Math.min(speed + PTConstants.WALK_ACCEL, PTConstants.WALK_MAX);
                    } else {
                        speed = 0.0D;
                    }
                    if (d.jumpBuf > 0 && onGround) {
                        vsp = PTConstants.JUMP;
                        jump(p, d, false);
                    }
                    if (in.sneak && onGround) {
                        d.setState(PTState.CROUCH);
                    }
                }
            }
            case THROW -> {
                speed = Math.max(0.0D, speed - PTConstants.SKID_DECEL);
                if (d.throwTicks > 0) d.throwTicks--;
                if (d.throwTicks <= 0) d.setState(d.holding ? PTState.HOLD : PTState.NORMAL);
            }
            case PILEDRIVER -> {
                speed = 0.0D;
                vsp -= PTConstants.SLAM_ACCEL;
                if (vsp < -1.8D) vsp = -1.8D;
                if (onGround && d.stateTicks > 0) {
                    piledriverLand(p, d);
                } else {
                    slamFx(p, vsp);
                }
            }
            case SLAM_LAND -> {
                speed = 0.0D;
                if (d.stateTicks > PTConstants.SLAM_LAND_TICKS) d.setState(PTState.NORMAL);
            }
            case WALL_CLING -> {
                speed = 0.0D;
                vsp = -2.0D * PTConstants.V;
                heading = Math.atan2(-d.wallNx, -d.wallNz);
                if (d.jumpBuf > 0) {
                    d.jumpBuf = 0;
                    vsp = PTConstants.WALL_JUMP_V;
                    speed = PTConstants.WALL_JUMP_H;
                    heading = Math.atan2(d.wallNx, d.wallNz);
                    d.momentum = true;
                    d.jumpCut = false;
                    d.setState(PTState.JUMP);
                    wallJumpFx(p);
                } else if (!in.grab || d.wallTicks <= 0) {
                    d.setState(PTState.JUMP);
                }
            }
            default -> {
            }
        }

        // ---------------- PHYSICS ----------------
        d.speed = speed;
        d.heading = heading;
        d.vsp = vsp;
        PTPackets.sendState(d.state, speed);

        double mx;
        double mz;
        if (d.state == PTState.CLIMB || d.state == PTState.WALL_CLING) {
            mx = -d.wallNx * 0.03D;
            mz = -d.wallNz * 0.03D;
        } else {
            mx = Math.sin(heading) * speed;
            mz = Math.cos(heading) * speed;
        }

        boolean skipGravity = d.state == PTState.SJUMP || d.state == PTState.SJUMP_PREP
                || d.state == PTState.CLIMB || d.state == PTState.SLAM || d.state == PTState.PILEDRIVER
                || d.state == PTState.WALL_CLING;
        if (!onGround && !skipGravity) {
            vsp -= PTConstants.GRAVITY;
            if (vsp < -PTConstants.MAX_FALL) vsp = -PTConstants.MAX_FALL;
        }

        double attemptedVy = vsp;
        p.setDeltaMovement(mx, vsp, mz);
        p.move(MoverType.SELF, p.getDeltaMovement());
        Vec3 applied = p.getDeltaMovement();
        d.vsp = applied.y;

        // wall contact from the resolved collision
        double intendedH = Math.hypot(mx, mz);
        double appliedH = Math.hypot(applied.x, applied.z);
        if (intendedH > 0.03D && appliedH < intendedH * 0.7D) {
            d.wallTicks = 4;
            double nx = applied.x - mx;
            double nz = applied.z - mz;
            double len = Math.hypot(nx, nz);
            if (len > 1.0E-4D) {
                d.wallNx = nx / len;
                d.wallNz = nz / len;
            }
        } else if (d.state != PTState.CLIMB && d.state != PTState.WALL_CLING) {
            if (d.wallTicks > 0) d.wallTicks--;
        }

        boolean nowGround = p.onGround();
        if (!onGround && nowGround) {
            onLand(p, d, in);
        }

        if (attemptedVy > 0.02D && applied.y < attemptedVy - 0.04D) {
            if (d.state == PTState.SJUMP || d.state == PTState.CLIMB) {
                d.setState(PTState.SJUMP_LAND);
                d.vsp = 0.0D;
                p.setDeltaMovement(applied.x, 0.0D, applied.z);
                slamImpactFx(p, 1);
            } else {
                d.vsp = 0.0D;
            }
        }

        d.grounded = nowGround;
        d.wasGrounded = onGround;
        d.prevJump = in.jump;
        d.prevGrab = in.grab;
        d.prevDash = in.dash;
        d.prevTaunt = in.taunt;
        d.prevSneak = in.sneak;
        if (d.jumpBuf > 0) d.jumpBuf--;
        if (d.grabBuf > 0) d.grabBuf--;
        if (d.dashBuf > 0) d.dashBuf--;
        if (d.tauntBuf > 0) d.tauntBuf--;

        p.setSprinting(false);
        p.resetFallDistance();
    }

    private static void onLand(LocalPlayer p, PTData d, Input in) {
        d.jumpCut = false;
        d.coyote = PTConstants.COYOTE_TICKS;
        switch (d.state) {
            case SLAM -> {
                d.setState(PTState.SLAM_LAND);
                d.vsp = 0.0D;
                PTPackets.sendAction(PTAction.SLAM_IMPACT);
                slamImpactFx(p, Math.min(3.0D, 1.0D + d.slamFall * 0.02D));
                p.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.7F);
            }
            case PILEDRIVER -> piledriverLand(p, d);
            case DIVE -> {
                d.setState(PTState.ROLL);
                d.rollTicks = 0;
                jumpDust(p);
            }
            case JUMP, CROUCH_JUMP -> {
                d.momentum = false;
                d.jumpCut = false;
                if (d.holding) d.setState(PTState.HOLD);
                else if (in.dash && d.speed > PTConstants.MACH2_MIN) d.setState(PTState.MACH);
                else d.setState(PTState.NORMAL);
                jumpDust(p);
            }
            case UPPERCUT -> d.setState(PTState.NORMAL);
            case SJUMP -> {
                d.setState(PTState.SJUMP_LAND);
                d.vsp = 0.0D;
            }
            case CLIMB -> {
                d.setState(PTState.NORMAL);
                d.speed = 0.0D;
            }
            default -> {
            }
        }
    }

    private static void piledriverLand(LocalPlayer p, PTData d) {
        d.setState(PTState.SLAM_LAND);
        d.vsp = 0.0D;
        PTPackets.sendAction(PTAction.PILEDRIVER_IMPACT);
        d.piledriving = false;
        d.holding = false;
        slamImpactFx(p, 3.0D);
        p.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.4F);
    }

    private static void jump(LocalPlayer p, PTData d, boolean momentum) {
        d.jumpBuf = 0;
        d.jumpCut = false;
        d.coyote = 0;
        d.momentum = momentum;
        d.setState(PTState.JUMP);
        jumpDust(p);
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.45F, 1.7F);
    }

    private static void startClimb(PTData d, double speed, boolean fromJump) {
        d.climbSpeed = Math.max(speed, PTConstants.MACH1_MIN);
        d.wallClimbTicks = 0;
        d.setState(PTState.CLIMB);
        d.speed = 0.0D;
    }

    private static void bump(LocalPlayer p, PTData d, double speed, double vsp) {
        d.setState(PTState.BUMP);
        d.vsp = 3.0D * PTConstants.V;
        d.speed = 0.0D;
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 0.7F);
        for (int i = 0; i < 6; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 1.2D,
                    p.getY() + p.getRandom().nextDouble() * 1.4D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 1.2D,
                    0.0D, 0.02D, 0.0D);
        }
    }

    private static int tierFor(double speed) {
        if (speed >= PTConstants.MACH4_MIN) return 4;
        if (speed >= PTConstants.MACH3_MIN) return 3;
        if (speed >= PTConstants.MACH2_MIN) return 2;
        return 1;
    }

    private static double headingFor(Player p, Input in) {
        if (in.hasInput) return Math.atan2(in.dirX, in.dirZ);
        float yaw = (float) Math.toRadians(p.getYRot());
        return Math.atan2(-Mth.sin(yaw), Mth.cos(yaw));
    }

    private static double angleDiff(double a, double b) {
        double diff = a - b;
        while (diff > Math.PI) diff -= Math.PI * 2.0D;
        while (diff < -Math.PI) diff += Math.PI * 2.0D;
        return diff;
    }

    private static double rotateToward(double current, double target, double step) {
        double diff = angleDiff(target, current);
        if (Math.abs(diff) <= step) return target;
        return current + Math.signum(diff) * step;
    }

    private static double approach(double value, double target, double step) {
        if (value < target) return Math.min(target, value + step);
        return Math.max(target, value - step);
    }

    private static boolean wallAhead(Player p, double nx, double nz) {
        if (Math.abs(nx) < 1.0E-4D && Math.abs(nz) < 1.0E-4D) return false;
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(-nx * 0.85D, 0.0D, -nz * 0.85D);
        BlockHitResult hit = p.level().clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK;
    }

    // ---------------- feedback (placeholder sounds; replace with Pizza Tower audio) ----------------

    private static void jumpDust(Player p) {
        for (int i = 0; i < 5; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 0.7D,
                    p.getY() + 0.08D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 0.7D,
                    0.0D, 0.03D, 0.0D);
        }
    }

    private static void machFx(LocalPlayer p, PTData d) {
        if (d.state != PTState.MACH) return;
        int tier = d.machTier;
        if (tier >= 2 && p.tickCount % 2 == 0) {
            p.level().addParticle(tier >= 4 ? ParticleTypes.FLAME : ParticleTypes.CLOUD,
                    p.getX() - Math.sin(d.heading) * 0.5D,
                    p.getY() + 0.2D,
                    p.getZ() - Math.cos(d.heading) * 0.5D,
                    0.0D, 0.0D, 0.0D);
        }
        if (tier >= 3 && p.tickCount % 3 == 0) {
            p.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 1.1D,
                    p.getY() + p.getRandom().nextDouble() * 1.6D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 1.1D,
                    0.0D, 0.0D, 0.0D);
        }
        if (p.tickCount % 4 == 0) {
            p.playSound(tier >= 3 ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_WEAK,
                    tier >= 3 ? 0.5F : 0.25F, tier >= 3 ? 1.8F : 1.4F);
        }
    }

    private static void skidFx(LocalPlayer p, double speed) {
        if (p.tickCount % 2 == 0 && speed > 0.1D) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 0.9D,
                    p.getY() + 0.1D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 0.9D,
                    0.0D, 0.01D, 0.0D);
        }
    }

    private static void rollFx(LocalPlayer p, double speed) {
        if (p.tickCount % 3 == 0) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX(), p.getY() + 0.25D, p.getZ(), 0.0D, 0.02D, 0.0D);
        }
    }

    private static void diveFx(Player p) {
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 0.9F);
        for (int i = 0; i < 4; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX(), p.getY() + 0.4D, p.getZ(), 0.0D, -0.05D, 0.0D);
        }
    }

    private static void slamStartFx(Player p) {
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.2F);
    }

    private static void slamFx(LocalPlayer p, double vsp) {
        if (vsp > 0.4D && p.tickCount % 2 == 0) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 0.7D,
                    p.getY() + 1.0D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 0.7D,
                    0.0D, 0.05D, 0.0D);
        }
    }

    private static void slamImpactFx(Player p, double power) {
        int count = (int) (10 + power * 8);
        for (int i = 0; i < count; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2.0D;
            double r = p.getRandom().nextDouble() * power;
            p.level().addParticle(i % 3 == 0 ? ParticleTypes.EXPLOSION : ParticleTypes.CLOUD,
                    p.getX() + Math.cos(a) * r,
                    p.getY() + 0.1D,
                    p.getZ() + Math.sin(a) * r,
                    0.0D, 0.05D, 0.0D);
        }
    }

    private static void climbFx(Player p) {
        if (p.tickCount % 2 == 0) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX(), p.getY() + 0.1D, p.getZ(), 0.0D, 0.0D, 0.0D);
            p.playSound(SoundEvents.PLAYER_ATTACK_WEAK, 0.2F, 1.7F);
        }
    }

    private static void wallJumpFx(Player p) {
        p.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6F, 1.2F);
        for (int i = 0; i < 5; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX(), p.getY() + 0.8D, p.getZ(), 0.0D, 0.0D, 0.0D);
        }
    }

    private static void superJumpPrepFx(Player p) {
        for (int i = 0; i < 8; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 1.3D,
                    p.getY() + p.getRandom().nextDouble() * 0.6D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 1.3D,
                    0.0D, 0.05D, 0.0D);
        }
    }

    private static void superJumpFx(Player p) {
        p.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9F, 1.3F);
        for (int i = 0; i < 20; i++) {
            p.level().addParticle(ParticleTypes.EXPLOSION,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 2.0D,
                    p.getY() + p.getRandom().nextDouble() * 2.0D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 2.0D,
                    0.0D, 0.05D, 0.0D);
        }
    }

    private static void shoulderBashFx(Player p) {
        p.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8F, 1.0F);
        for (int i = 0; i < 10; i++) {
            p.level().addParticle(ParticleTypes.CLOUD,
                    p.getX(), p.getY() + 1.0D, p.getZ(), 0.0D, 0.0D, 0.0D);
        }
    }

    private static void grabSlideFx(Player p) {
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.0F);
    }

    private static void tauntFx(Player p) {
        p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 1.6F);
        for (int i = 0; i < 6; i++) {
            p.level().addParticle(ParticleTypes.NOTE,
                    p.getX() + (p.getRandom().nextDouble() - 0.5D) * 1.4D,
                    p.getY() + 1.4D + p.getRandom().nextDouble() * 0.8D,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5D) * 1.4D,
                    0.0D, 0.0D, 0.0D);
        }
    }

    private static void superTauntFx(Player p) {
        p.playSound(SoundEvents.END_PORTAL_SPAWN, 1.0F, 1.6F);
        for (int i = 0; i < 40; i++) {
            double a = i / 40.0D * Math.PI * 2.0D;
            p.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    p.getX() + Math.cos(a) * 2.5D,
                    p.getY() + 1.0D + p.getRandom().nextDouble() * 1.5D,
                    p.getZ() + Math.sin(a) * 2.5D,
                    Math.cos(a) * 0.2D, 0.1D, Math.sin(a) * 0.2D);
        }
    }

    /** Input snapshot for one tick. */
    public static final class Input {
        public final boolean forward;
        public final boolean back;
        public final boolean left;
        public final boolean right;
        public final boolean jump;
        public final boolean sneak;
        public final boolean dash;
        public final boolean grab;
        public final boolean taunt;
        public final boolean upLook;
        public final boolean hasInput;
        public final double dirX;
        public final double dirZ;

        public final boolean jumpPressed;
        public final boolean sneakPressed;
        public final boolean grabPressed;
        public final boolean dashPressed;
        public final boolean tauntPressed;

        public Input(Minecraft mc, LocalPlayer p) {
            this.forward = mc.options.keyUp.isDown();
            this.back = mc.options.keyDown.isDown();
            this.left = mc.options.keyLeft.isDown();
            this.right = mc.options.keyRight.isDown();
            this.jump = mc.options.keyJump.isDown();
            this.sneak = mc.options.keyShift.isDown();
            this.dash = PTKeys.DASH.isDown();
            this.grab = PTKeys.GRAB.isDown();
            this.taunt = PTKeys.TAUNT.isDown();
            this.upLook = p.getXRot() < -55.0F;

            float yaw = (float) Math.toRadians(p.getYRot());
            double fx = -Mth.sin(yaw);
            double fz = Mth.cos(yaw);
            double rx = -Mth.cos(yaw);
            double rz = -Mth.sin(yaw);
            double f = (forward ? 1.0D : 0.0D) - (back ? 1.0D : 0.0D);
            double s = (right ? 1.0D : 0.0D) - (left ? 1.0D : 0.0D);
            double dx = fx * f + rx * s;
            double dz = fz * f + rz * s;
            double len = Math.hypot(dx, dz);
            if (len > 0.001D) {
                this.dirX = dx / len;
                this.dirZ = dz / len;
                this.hasInput = true;
            } else {
                this.dirX = 0.0D;
                this.dirZ = 0.0D;
                this.hasInput = false;
            }

            PTData d = PTData.get(p);
            this.jumpPressed = jump && !d.prevJump;
            this.sneakPressed = sneak && !d.prevSneak;
            this.grabPressed = grab && !d.prevGrab;
            this.dashPressed = dash && !d.prevDash;
            this.tauntPressed = taunt && !d.prevTaunt;
        }
    }
}
