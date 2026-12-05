package com.pizzatower.server;

import com.pizzatower.PTAttachments;
import com.pizzatower.PTConfig;
import com.pizzatower.PTConstants;
import com.pizzatower.network.PTPackets;
import com.pizzatower.physics.PTState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PTServerEvents {
    private static final Map<UUID, Thrown> THROWN = new HashMap<>();

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;
        PTServerData d = PTServerData.get(player);

        Vec3 now = player.position();
        double measured = d.lastPos == null ? 0.0D : now.subtract(d.lastPos).horizontalDistance();
        d.lastPos = now;

        if (!d.handshaken) return;

        if (d.comboTicks > 0) {
            d.comboTicks--;
            if (d.comboTicks <= 0) {
                d.clearCombo();
                PTPackets.sync(player);
            }
        }

        d.stateAge++;
        if (d.stateAge > 6) {
            d.state = PTState.NORMAL;
            d.speed = 0.0D;
        }

        followHeld(player, d);

        double speed = Math.max(d.speed, measured);
        if (speed > PTConstants.MACH1_MIN * 0.9D) {
            contactDamage(player, d, speed);
        }

        if (d.state == PTState.SJUMP) {
            superJumpContact(player);
        }

        if (PTConfig.MACH_BLOCK_BREAKING.get() && d.state == PTState.MACH
                && d.speed >= PTConstants.MACH3_MIN && player.onGround()) {
            breakSoftBlocks(player);
        }

        if (++d.syncTicks % 4 == 0) {
            PTPackets.sync(player);
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (THROWN.isEmpty()) return;
        Iterator<Map.Entry<UUID, Thrown>> it = THROWN.entrySet().iterator();
        while (it.hasNext()) {
            Thrown t = it.next().getValue();
            Entity entity = t.level.getEntity(t.entityId);
            if (entity == null || !entity.isAlive() || --t.ticks <= 0) {
                it.remove();
                continue;
            }
            entity.setDeltaMovement(t.velocity);
            entity.hurtMarked = true;
            if (entity.horizontalCollision || entity.verticalCollision) {
                it.remove();
                continue;
            }
            AABB hitbox = entity.getBoundingBox().inflate(0.35D);
            List<LivingEntity> hits = t.level.getEntitiesOfClass(LivingEntity.class, hitbox,
                    living -> living != entity && living.isAlive()
                            && !living.getUUID().equals(t.ownerId)
                            && !living.getData(PTAttachments.HELD));
            for (LivingEntity target : hits) {
                if (!t.hit.add(target.getUUID())) continue;
                Player owner = t.level.getPlayerByUUID(t.ownerId);
                DamageSource source = owner != null
                        ? t.level.damageSources().playerAttack(owner)
                        : t.level.damageSources().generic();
                target.hurt(source, t.damage);
                target.setDeltaMovement(t.velocity.scale(0.85D).add(0.0D, 0.12D, 0.0D));
                target.hurtMarked = true;
                t.level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.8D, target.getZ(),
                        6, 0.25D, 0.25D, 0.25D, 0.08D);
                t.level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                        SoundSource.PLAYERS, 0.7F, 1.1F);
            }
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide()) return;
        LivingEntity credit = dead.getKillCredit();
        if (credit instanceof ServerPlayer player) {
            PTServerData d = PTServerData.get(player);
            if (d.handshaken) {
                d.addCombo(1);
                d.comboTicks = PTConfig.COMBO_TIME.get();
                PTPackets.sync(player);
            }
        }
        if (dead instanceof ServerPlayer player) {
            PTServerData.get(player).clearCombo();
            releaseHeld(player);
        }
    }

    @SubscribeEvent
    public void onLivingHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;
        PTServerData d = PTServerData.get(player);
        if (!d.handshaken) return;

        if (d.isParrying(player.tickCount)) {
            DamageSource source = event.getSource();
            Entity direct = source.getDirectEntity();
            Entity attacker = source.getEntity();
            if (direct != null || attacker != null) {
                event.setCanceled(true);
                d.parryUntil = -1L;
                d.parryFlash = player.tickCount;
                d.addCombo(1);
                d.comboTicks = PTConfig.COMBO_TIME.get();
                player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK,
                        SoundSource.PLAYERS, 1.0F, 1.8F);
                player.serverLevel().sendParticles(ParticleTypes.CRIT,
                        player.getX(), player.getY() + 1.0D, player.getZ(), 30, 0.6D, 0.6D, 0.6D, 0.25D);
                if (direct instanceof Projectile projectile) {
                    Vec3 reversed = projectile.getDeltaMovement().scale(-1.4D);
                    projectile.setDeltaMovement(reversed);
                    projectile.hurtMarked = true;
                    projectile.setOwner(player);
                } else if (attacker instanceof LivingEntity living && living != player) {
                    living.hurt(player.damageSources().playerAttack(player),
                            (float) (10.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
                    living.setDeltaMovement(living.position().subtract(player.position()).normalize().scale(0.8D)
                            .add(0.0D, 0.4D, 0.0D));
                    living.hurtMarked = true;
                }
                PTPackets.sync(player);
                PTPackets.fx(player, (byte) 0, player.getX(), player.getY(), player.getZ());
            }
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && PTConfig.NO_FALL_DAMAGE.get()) {
            boolean shaken = PTServerData.get(player).handshaken;
            com.pizzatower.PizzaTowerMod.LOGGER.info("[PT-DEBUG] fall distance={} handshaken={} cancel={}",
                    event.getDistance(), shaken, shaken);
            if (shaken) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            releaseHeld(player);
            PTServerData.remove(player);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        THROWN.clear();
    }

    private void followHeld(ServerPlayer player, PTServerData d) {
        if (d.grabbedId == -1) return;
        Entity held = player.serverLevel().getEntity(d.grabbedId);
        if (held == null || !held.isAlive()) {
            d.grabbedId = -1;
            d.piledriving = false;
            PTPackets.sync(player);
            return;
        }
        Vec3 look = player.getLookAngle();
        double x = player.getX() + look.x * 0.35D;
        double y = player.getY() + player.getEyeHeight() + 0.55D;
        double z = player.getZ() + look.z * 0.35D;
        held.setPos(x, y, z);
        held.setDeltaMovement(Vec3.ZERO);
        held.resetFallDistance();
        held.hurtMarked = true;
        if (d.piledriving) {
            held.setPos(player.getX(), player.getY() + 0.2D, player.getZ());
        }
    }

    private void releaseHeld(ServerPlayer player) {
        PTServerData d = PTServerData.get(player);
        if (d.grabbedId != -1) {
            Entity held = player.serverLevel().getEntity(d.grabbedId);
            if (held != null) PTServerActions.releaseHeld(held);
            d.grabbedId = -1;
        }
        d.piledriving = false;
    }

    private void contactDamage(ServerPlayer player, PTServerData d, double speed) {
        boolean lethal = d.state == PTState.MACH && speed >= PTConstants.MACH3_MIN;
        if (d.state != PTState.MACH && d.state != PTState.ROLL && d.state != PTState.DIVE
                && d.state != PTState.GRAB_SLIDE && d.state != PTState.SKID) {
            return;
        }
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0.0D, look.z);
        if (dir.lengthSqr() < 1.0E-5D) return;
        dir = dir.normalize();

        AABB box = player.getBoundingBox().inflate(0.6D, 0.6D, 0.6D)
                .expandTowards(dir.x * 0.9D, 0.0D, dir.z * 0.9D);
        long time = player.level().getGameTime();
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !e.getData(PTAttachments.HELD)
                        && !(e instanceof Player other && (other.isCreative() || other.isSpectator())))) {
            long last = target.getData(PTAttachments.CONTACT);
            if (time - last < 8L) continue;
            target.setData(PTAttachments.CONTACT, time);
            if (lethal) {
                target.hurt(player.damageSources().playerAttack(player),
                        (float) (speed * 14.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
                target.setDeltaMovement(dir.scale(0.8D).add(0.0D, 0.35D, 0.0D));
                player.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                        SoundSource.PLAYERS, 0.8F, 0.9F);
            } else {
                if (d.state == PTState.ROLL || d.state == PTState.DIVE
                        || d.state == PTState.GRAB_SLIDE || d.state == PTState.SKID) {
                    target.hurt(player.damageSources().playerAttack(player),
                            (float) ((4.0D + speed * 8.0D) * PTConfig.DAMAGE_MULTIPLIER.get()));
                }
                target.setDeltaMovement(target.getDeltaMovement().add(dir.scale(0.45D)).add(0.0D, 0.15D, 0.0D));
                target.hurtMarked = true;
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1));
            }
        }
    }

    private void superJumpContact(ServerPlayer player) {
        long time = player.level().getGameTime();
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(0.8D),
                e -> e != player && e.isAlive() && !(e instanceof Player))) {
            long last = target.getData(PTAttachments.SJUMP);
            if (time - last < 5L) continue;
            target.setData(PTAttachments.SJUMP, time);
            target.hurt(player.damageSources().playerAttack(player),
                    (float) (8.0D * PTConfig.DAMAGE_MULTIPLIER.get()));
            target.setDeltaMovement(0.0D, 0.6D, 0.0D);
            target.hurtMarked = true;
        }
    }

    private void breakSoftBlocks(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 center = player.position().add(look.x * 1.1D, 0.6D, look.z * 1.1D);
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(center);
        net.minecraft.world.level.block.state.BlockState state = player.level().getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity()) return;
        float hardness = state.getDestroySpeed(player.level(), pos);
        if (hardness >= 0.0F && hardness <= 0.5F) {
            player.serverLevel().destroyBlock(pos, false, player);
        }
    }

    public static void markThrown(Entity entity, ServerPlayer owner, Vec3 velocity, int ticks, float damage) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        THROWN.put(entity.getUUID(), new Thrown(entity.getUUID(), owner.getUUID(), level, velocity, ticks, damage));
    }

    private static final class Thrown {
        final UUID entityId;
        final UUID ownerId;
        final ServerLevel level;
        final Vec3 velocity;
        int ticks;
        final float damage;
        final java.util.Set<UUID> hit = new java.util.HashSet<>();

        Thrown(UUID entityId, UUID ownerId, ServerLevel level, Vec3 velocity, int ticks, float damage) {
            this.entityId = entityId;
            this.ownerId = ownerId;
            this.level = level;
            this.velocity = velocity;
            this.ticks = ticks;
            this.damage = damage;
        }
    }
}
