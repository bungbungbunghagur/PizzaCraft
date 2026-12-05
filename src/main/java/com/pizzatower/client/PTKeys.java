package com.pizzatower.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public final class PTKeys {
    public static final String CATEGORY = "key.categories.pizzatower";

    public static final KeyMapping DASH = new KeyMapping("key.pizzatower.dash",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, CATEGORY);
    public static final KeyMapping GRAB = new KeyMapping("key.pizzatower.grab",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping TAUNT = new KeyMapping("key.pizzatower.taunt",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping TOGGLE = new KeyMapping("key.pizzatower.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);

    private PTKeys() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(DASH);
        event.register(GRAB);
        event.register(TAUNT);
        event.register(TOGGLE);
    }
}
