package com.pizzatower.server;

import com.pizzatower.PTAttachments;
import com.pizzatower.PTConfig;
import com.pizzatower.network.PTAction;
import com.pizzatower.network.PTPackets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public final class PTServerActions {
    private PTServerActions() {
    }

    public static void handle(ServerPlayer player, PTAction action) {
        PTServerData d = PTServerData.get(player);
        switch (action) {
            case GRAB -> {
                if (d.grabbedId == -1) grab(player, d);
            }
            case THROW_FORWARD -> throwHeld(player, d, 0);
            case THROW_UP -> throwHeld(player, d, 1);
            case THROW_BACK -> throwHeld(player, d, 2);
            case PILEDRIVER -> {
                if (d.grabbedId != -1) d.piledriving = true;
            }
            case PILEDRIVER_IMPACT -> piledriverImpact(player, d);
            case SLAM_IMPACT -> slamImpact(player, 3.2D, 4.0F, false);
            case UPPERCUT -> uppercut(player);
            case TAUNT -> {
                d.parryUntil = player.tickCount + PTConfig.PARRY_WINDOW.get();
                player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(),
                        SoundSource.PLAYERS, 0.7F, 1.5F);
            }
            case SUPER_TAUNT -> superTaunt(player, d);
        }
    }

    private static void grab(ServerPlayer player, PTServerData d) {
        double reach = PTConfig.GRAB_REACH.get();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        AABB area = player.getBoundingBox().inflate(reach + 1.0D, 1.5D, reach + 1.0D);
        List<LivingEntity> candidates = player.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && e.isAlive() && e.isPickable() && !(e instanceof Player)
                        && !e.getData(PTAttachments.HELD));
        LivingEntity best = candidates.stream()
                .filter(e -> {
                    Vec3 rel = e.getBoundingBox().getCenter().subtract(eye);
                    double dist = rel.length();
                    return dist <= reach && rel.normalize().dot(look) > 0.35D;
                })
                .min(Comparator.comparingDouble(e -> eye.distanceToSqr(e.getBoundingBox().getCenter())))
                .orElse(null);
        if (best == null) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                    SoundSource.PLAYERS, 0.6F, 1.4F);
            return;
        }
        d.grabbedId = best.getId();
        d.piledriving = false;
        best.setNoGravity(true);
        best.setDeltaMovement(Vec3.ZERO);
        best.setYRot(player.getYRot());
        best.setYHeadRot(player.getYRot());
        if (best instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setTarget(null);
        }
        best.setData(PTAttachments.HELD, true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 0.7F, 1.2F);
        ((ServerLevel) player.level()).sendParticles(ParticleTypes.CRIT, best.getX(), best.getY() + 1.0D,
                best.getZ(), 8, 0.4D, 0.4D, 0.4D, 0.05D);
        PTPackets.sync(player);
    }

    private static void throwHeld(ServerPlayer player, PTServerData d, int mode) {
        Entity held = player.serverLevel().getEntity(d.grabbedId);
        if (held == null) {
            d.grabbedId = -1;
            PTPackets.sync(player);
            return;
        }
        Vec3 dir;
        if (mode == 1) dir = new Vec3(0.0D, 1.0D, 0.0D);
        else if (mode == 2) dir = player.getLookAngle().scale(-1.0D).add(0.0D, 0.15D, 0.0D).normalize();
        else dir = player.getLookAngle().add(0.0D, 0.08D, 0.0D).normalize();

        releaseHeld(held);
        held.setPos(player.getX() + dir.x * 0.8D, player.getEyeY() + 0.2D, player.getZ() + dir.z * 0.8D);
        Vec3 velocity = dir.scale(com.pizzatower.PTConstants.THROW_SPEED);
        held.setDeltaMovement(velocity);
        held.hurtMarked = true;
        if (held instanceof LivingEntity living) {
            living.setYRot((float) (Math.toDegrees(Math.atan2(dir.x, dir.z))));
            living.setYHeadRot(living.getYRot());
        }
        d.grabbedId = -1;
        d.piledriving = false;
        PTServerEvents.markThrown(held, player, velocity, 60,
                (float) (8.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 0.8F, 1.0F);
        PTPackets.sync(player);
    }

    public static void releaseHeld(Entity held) {
        held.setNoGravity(false);
        held.setData(PTAttachments.HELD, false);
        if (held instanceof Mob mob) mob.setNoAi(false);
    }

    private static void piledriverImpact(ServerPlayer player, PTServerData d) {
        Entity held = player.serverLevel().getEntity(d.grabbedId);
        int heldId = d.grabbedId;
        if (held != null) {
            releaseHeld(held);
            if (held instanceof LivingEntity living) {
                living.hurt(player.damageSources().playerAttack(player),
                        (float) (14.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
                living.setDeltaMovement(0.0D, 0.2D, 0.0D);
            }
        }
        d.grabbedId = -1;
        d.piledriving = false;
        slamImpact(player, 4.5D, 8.0F, true, heldId);
        PTPackets.sync(player);
    }

    private static void slamImpact(ServerPlayer player, double radius, float damage, boolean stronger) {
        slamImpact(player, radius, damage, stronger, -1);
    }

    private static void slamImpact(ServerPlayer player, double radius, float damage, boolean stronger,
                                   int excludeId) {
        ServerLevel level = player.serverLevel();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius, 2.0D, radius),
                e -> e != player && e.isAlive() && !(e instanceof Player) && e.getId() != excludeId);
        for (LivingEntity e : targets) {
            Vec3 away = e.position().subtract(player.position());
            if (away.lengthSqr() < 1.0E-3D) away = new Vec3(0.0D, 1.0D, 0.0D);
            e.hurt(player.damageSources().playerAttack(player),
                    (float) (damage * PTConfig.DAMAGE_MULTIPLIER.get()));
            e.setDeltaMovement(away.normalize().scale(stronger ? 0.9D : 0.6D).add(0.0D, 0.45D, 0.0D));
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1));
        }
        level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.2D, player.getZ(),
                stronger ? 8 : 4, 1.2D, 0.2D, 1.2D, 0.02D);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.3D, player.getZ(),
                24, radius * 0.5D, 0.2D, radius * 0.5D, 0.08D);
        level.playSound(null, player.blockPosition(),
                SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS, stronger ? 1.0F : 0.7F, stronger ? 0.9F : 1.3F);
    }

    private static void uppercut(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        AABB box = player.getBoundingBox().inflate(1.1D, 1.4D, 1.1D)
                .expandTowards(look.x * 0.9D, 1.0D, look.z * 0.9D);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !(e instanceof Player))) {
            e.hurt(player.damageSources().playerAttack(player),
                    (float) (6.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
            e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.65D, 0.0D));
            e.hurtMarked = true;
        }
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 0.8F, 1.5F);
    }

    private static void superTaunt(ServerPlayer player, PTServerData d) {
        if (!d.superReady && d.combo < 10) return;
        ServerLevel level = player.serverLevel();
        double radius = PTConfig.SUPER_TAUNT_RADIUS.get();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive()
                        && (e.getType().getCategory() == MobCategory.MONSTER
                        || e instanceof net.minecraft.world.entity.monster.Enemy)
                        && !(e instanceof Player));
        for (LivingEntity e : targets) {
            e.hurt(player.damageSources().playerAttack(player), 1000.0F);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0D, player.getZ(),
                120, radius * 0.5D, 1.5D, radius * 0.5D, 0.2D);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 1.0D, player.getZ(),
                6, 2.0D, 1.0D, 2.0D, 0.0D);
        level.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN,
                SoundSource.PLAYERS, 1.0F, 1.6F);
        d.clearCombo();
        PTPackets.sync(player);
    }
}
