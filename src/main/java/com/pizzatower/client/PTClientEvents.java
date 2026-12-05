package com.pizzatower.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pizzatower.PTConfig;
import com.pizzatower.PTConstants;
import com.pizzatower.network.PTPackets;
import com.pizzatower.physics.PTData;
import com.pizzatower.physics.PTState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * All client presentation: HUD, FOV, the rolling animation and the toggle key.
 */
public final class PTClientEvents {
    private PTClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        while (PTKeys.TOGGLE.consumeClick()) {
            PTClientState.peppinoMode = !PTClientState.peppinoMode;
            mc.player.displayClientMessage(Component.literal(
                    "Peppino mode: " + (PTClientState.peppinoMode ? "ON" : "OFF")), true);
        }

        if (PTClientState.peppinoMode) {
            // Vanilla sprint would fight the Mach Run; keep its FOV and particles off.
            mc.player.setSprinting(false);
        }
    }

    @SubscribeEvent
    public static void onLoggedIn(ClientPlayerNetworkEvent.LoggingIn event) {
        PTClientState.reset();
        PTClientState.peppinoMode = PTConfig.ENABLED.get();
        PTPackets.hello();
    }

    @SubscribeEvent
    public static void onLoggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (event.getPlayer() != null) PTData.remove(event.getPlayer());
        PTClientState.reset();
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (player == null || !PTClientState.peppinoMode) return;
        PTData d = PTData.peek(player);
        if (d == null) return;
        if (d.state == PTState.MACH || d.state == PTState.SKID) {
            float frac = (float) Math.min(1.0D, d.speed / PTConstants.MACH_MAX);
            event.setNewFovModifier(event.getFovModifier() * (1.0F + 0.22F * frac));
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        PTData d = PTData.peek(player);
        if (d == null || d.state != PTState.ROLL) return;
        PoseStack ps = event.getPoseStack();
        float partial = event.getPartialTick();
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        float angle = ((player.tickCount + partial) * 26.0F) % 360.0F;
        ps.translate(0.0D, 0.9D, 0.0D);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotationDegrees(angle));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(0.0D, -0.9D, 0.0D);
        ps.scale(0.7F, 0.7F, 0.7F);
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiEvent.Post event) {
        if (!PTConfig.SHOW_HUD.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        PTData d = PTData.peek(mc.player);
        if (d == null) return;
        if (!PTClientState.peppinoMode) return;

        GuiGraphics g = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();

        // Combo meter
        if (PTClientState.combo > 0) {
            int x = 10;
            int y = 10;
            g.fill(x - 4, y - 4, x + 156, y + 34, 0x90000000);
            g.drawString(mc.font, "COMBO", x, y, 0xFFFFD54A, true);
            g.drawString(mc.font, String.valueOf(PTClientState.combo), x + 58, y - 2, 0xFFFFFFFF, true);
            int max = Math.max(1, PTConfig.COMBO_TIME.get());
            float frac = Mth.clamp(PTClientState.comboTicks / (float) max, 0.0F, 1.0F);
            g.fill(x, y + 18, x + 140, y + 22, 0x66000000);
            int barColor = frac > 0.5F ? 0xFFFF9B1C : 0xFFFF3B1C;
            g.fill(x, y + 18, x + (int) (140 * frac), y + 22, barColor);
            if (PTClientState.superReady) {
                g.drawString(mc.font, "SUPER TAUNT: LOOK UP + V", x, y + 25, 0xFF66E0FF, true);
            }
        }

        // Mach meter
        if (d.state == PTState.MACH || d.state == PTState.SKID) {
            int barWidth = 170;
            int x = (width - barWidth) / 2;
            int y = height - 58;
            float frac = (float) Math.min(1.0D, d.speed / PTConstants.MACH_MAX);
            int color = d.machTier >= 4 ? 0xFFFF3B3B : d.machTier >= 3 ? 0xFFFF9B1C
                    : d.machTier >= 2 ? 0xFFFFE14A : 0xFFB8FF6A;
            g.fill(x - 1, y - 1, x + barWidth + 1, y + 8, 0xB0000000);
            g.fill(x, y, x + (int) (barWidth * frac), y + 6, color);
            g.drawString(mc.font, "MACH " + d.machTier, x + barWidth + 6, y - 1, color, true);
        }

        // Parry window around the crosshair
        if (PTClientState.parryFlash > 0) {
            int cx = width / 2;
            int cy = height / 2;
            int color = 0xFF6FE7FF;
            g.fill(cx - 11, cy - 1, cx - 5, cy + 1, color);
            g.fill(cx + 5, cy - 1, cx + 11, cy + 1, color);
            g.fill(cx - 1, cy - 11, cx + 1, cy - 5, color);
            g.fill(cx - 1, cy + 5, cx + 1, cy + 11, color);
        }

        // Grab prompt
        if (PTClientState.grabbedId != -1 && mc.level != null) {
            Entity held = mc.level.getEntity(PTClientState.grabbedId);
            if (held != null) {
                String name = held.getName().getString();
                String text = name + "  |  R throw   Look up + R throw up   Shift + R piledriver";
                int tw = mc.font.width(text);
                g.drawString(mc.font, text, (width - tw) / 2, height - 72, 0xFFFFFFFF, true);
            }
        }

        if (PTConfig.SHOW_DEBUG.get()) {
            String text = d.state.name() + "  " + String.format("%.3f", d.speed) + " b/t  tier " + d.machTier;
            g.drawString(mc.font, text, 10, height - 30, 0xFFB0FFB0, true);
        }
    }

    public static void onFx(byte type, double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (type == 0) {
            for (int i = 0; i < 20; i++) {
                double a = mc.level.random.nextDouble() * Math.PI * 2.0D;
                mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        x + Math.cos(a) * 0.8D, y + 1.0D + mc.level.random.nextDouble() * 0.8D,
                        z + Math.sin(a) * 0.8D, Math.cos(a) * 0.1D, 0.05D, Math.sin(a) * 0.1D);
            }
            if (mc.player != null) mc.player.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.9F);
        }
    }
}
