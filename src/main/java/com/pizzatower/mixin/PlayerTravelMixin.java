package com.pizzatower.mixin;

import com.pizzatower.client.PTPhysics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge 1.21.1 runs in the official (Mojmap) namespace, so no refmap is needed and the
 * mixin is marked remap = false. The client-only engine class is only touched after the
 * physical-client check, so a dedicated server never tries to load it.
 */
@Mixin(value = LivingEntity.class, remap = false)
public abstract class PlayerTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void pizzatower$travel(Vec3 motion, CallbackInfo ci) {
        if (FMLEnvironment.dist.isClient()
                && (Object) this instanceof Player player
                && PTPhysics.handleTravel(player)) {
            ci.cancel();
        }
    }
}
