package com.pizzatower.client;

import com.pizzatower.physics.PTData;
import com.pizzatower.physics.PTState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

/**
 * Procedural poses. There are no sprites and no textures: every action is expressed
 * through the vanilla player skeleton, so it works with any skin.
 */
public final class PTAnimator {
    private PTAnimator() {
    }

    public static void apply(PlayerModel<?> model, AbstractClientPlayer player, float ageInTicks) {
        PTData d = PTData.peek(player);
        if (d == null) return;
        PTState s = d.state;
        if (s == PTState.NORMAL || s == PTState.IDLE) return;

        float t = ageInTicks;
        float swing = Mth.sin(t * 0.9F);
        float swing2 = Mth.sin(t * 0.9F + (float) Math.PI);

        switch (s) {
            case MACH -> {
                float lean = d.machTier >= 3 ? 0.95F : 0.55F;
                model.body.xRot = lean;
                model.head.xRot = -lean * 0.75F;
                model.rightArm.xRot = -0.4F + swing * 0.9F;
                model.leftArm.xRot = -0.4F + swing2 * 0.9F;
                model.rightArm.zRot = -0.15F;
                model.leftArm.zRot = 0.15F;
                model.rightLeg.xRot = swing2 * 1.1F;
                model.leftLeg.xRot = swing * 1.1F;
            }
            case SKID -> {
                model.body.xRot = -0.45F;
                model.head.xRot = 0.25F;
                model.rightArm.xRot = -0.6F;
                model.rightArm.zRot = -1.2F;
                model.leftArm.xRot = -0.6F;
                model.leftArm.zRot = 1.2F;
                model.rightLeg.xRot = 0.9F;
                model.leftLeg.xRot = -0.5F;
            }
            case JUMP, CROUCH_JUMP -> {
                model.body.xRot = 0.15F;
                model.rightArm.xRot = -2.1F;
                model.leftArm.xRot = -2.1F;
                model.rightLeg.xRot = 0.8F;
                model.leftLeg.xRot = 0.3F;
                if (d.momentum) {
                    model.body.xRot = 0.55F;
                    model.head.xRot = -0.2F;
                }
            }
            case ROLL, GRAB_SLIDE -> {
                model.body.xRot = 0.95F;
                model.head.xRot = 0.75F;
                model.rightArm.xRot = 1.5F;
                model.leftArm.xRot = 1.5F;
                model.rightArm.zRot = -0.5F;
                model.leftArm.zRot = 0.5F;
                model.rightLeg.xRot = 1.6F;
                model.leftLeg.xRot = 1.6F;
            }
            case DIVE -> {
                model.body.xRot = 1.35F;
                model.head.xRot = 0.55F;
                model.rightArm.xRot = -0.35F;
                model.leftArm.xRot = -0.35F;
                model.rightLeg.xRot = -0.35F;
                model.leftLeg.xRot = -0.35F;
            }
            case SLAM, PILEDRIVER -> {
                model.body.xRot = 0.45F;
                model.head.xRot = 0.45F;
                model.rightArm.xRot = -2.4F;
                model.leftArm.xRot = -2.4F;
                model.rightArm.zRot = -0.25F;
                model.leftArm.zRot = 0.25F;
                model.rightLeg.xRot = 1.1F;
                model.leftLeg.xRot = 1.1F;
            }
            case SLAM_LAND -> {
                model.body.xRot = 0.9F;
                model.head.xRot = -0.3F;
                model.rightArm.xRot = 0.5F;
                model.leftArm.xRot = 0.5F;
                model.rightLeg.xRot = -0.8F;
                model.leftLeg.xRot = 0.8F;
            }
            case UPPERCUT -> {
                model.body.xRot = -0.2F;
                model.rightArm.xRot = -2.9F;
                model.leftArm.xRot = 0.35F;
                model.head.xRot = -0.35F;
                model.rightLeg.xRot = -0.2F;
                model.leftLeg.xRot = 0.2F;
            }
            case CLIMB -> {
                model.body.xRot = -0.1F;
                model.head.xRot = -0.3F;
                model.rightArm.xRot = -2.2F + swing * 0.5F;
                model.leftArm.xRot = -2.2F + swing2 * 0.5F;
                model.rightLeg.xRot = 0.5F + swing * 0.35F;
                model.leftLeg.xRot = 0.5F + swing2 * 0.35F;
            }
            case WALL_CLING -> {
                model.body.xRot = 0.15F;
                model.rightArm.xRot = -2.5F;
                model.leftArm.xRot = -2.5F;
                model.rightLeg.xRot = 0.4F;
                model.leftLeg.xRot = 0.4F;
            }
            case SJUMP_PREP -> {
                model.body.xRot = 0.65F;
                model.head.xRot = -0.4F;
                model.rightArm.xRot = 1.1F;
                model.leftArm.xRot = 1.1F;
                model.rightLeg.xRot = 1.1F;
                model.leftLeg.xRot = 1.1F;
            }
            case SJUMP -> {
                model.body.xRot = 0.0F;
                model.head.xRot = -0.35F;
                model.rightArm.xRot = -3.0F;
                model.leftArm.xRot = -3.0F;
                model.rightArm.zRot = -0.15F;
                model.leftArm.zRot = 0.15F;
                model.rightLeg.xRot = 0.15F;
                model.leftLeg.xRot = 0.15F;
            }
            case SJUMP_LAND, BUMP -> {
                model.body.xRot = -0.25F;
                model.head.xRot = -0.5F;
                model.rightArm.xRot = -0.5F;
                model.leftArm.xRot = -0.5F;
                model.rightArm.zRot = -1.3F;
                model.leftArm.zRot = 1.3F;
                model.rightLeg.xRot = 0.5F;
                model.leftLeg.xRot = -0.5F;
            }
            case TAUNT -> {
                model.body.xRot = -0.15F;
                model.head.xRot = -0.35F;
                model.rightArm.xRot = -2.6F;
                model.rightArm.zRot = -0.45F;
                model.leftArm.xRot = 0.25F;
                model.rightLeg.xRot = -0.15F;
                model.leftLeg.xRot = 0.15F;
            }
            case GRAB -> {
                model.body.xRot = 0.25F;
                model.rightArm.xRot = -1.5F;
                model.leftArm.xRot = -1.5F;
                model.rightArm.zRot = -0.2F;
                model.leftArm.zRot = 0.2F;
            }
            case HOLD -> {
                model.body.xRot = -0.1F;
                model.head.xRot = -0.25F;
                model.rightArm.xRot = -2.75F;
                model.leftArm.xRot = -2.75F;
                model.rightArm.zRot = -0.1F;
                model.leftArm.zRot = 0.1F;
            }
            case THROW -> {
                model.body.xRot = 0.55F;
                model.head.xRot = 0.15F;
                model.rightArm.xRot = -1.9F;
                model.leftArm.xRot = -1.9F;
                model.rightLeg.xRot = 0.6F;
                model.leftLeg.xRot = -0.3F;
            }
            case CROUCH -> {
                model.body.xRot = 0.55F;
                model.head.xRot = -0.35F;
                model.rightLeg.xRot = 1.0F;
                model.leftLeg.xRot = 1.0F;
            }
            default -> {
            }
        }

        // PlayerModel keeps copies for the jacket, sleeves and pants; keep them in sync.
        model.hat.copyFrom(model.head);
        copy(model.body, model.jacket);
        copy(model.rightArm, model.rightSleeve);
        copy(model.leftArm, model.leftSleeve);
        copy(model.rightLeg, model.rightPants);
        copy(model.leftLeg, model.leftPants);
    }

    private static void copy(ModelPart from, ModelPart to) {
        to.xRot = from.xRot;
        to.yRot = from.yRot;
        to.zRot = from.zRot;
    }
}
