package com.pizzatower;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class PTConfig {
    private PTConfig() {
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue NO_FALL_DAMAGE;
    public static final ModConfigSpec.BooleanValue SHOW_HUD;
    public static final ModConfigSpec.BooleanValue SHOW_DEBUG;
    public static final ModConfigSpec.BooleanValue MACH_BLOCK_BREAKING;
    public static final ModConfigSpec.IntValue PARRY_WINDOW;
    public static final ModConfigSpec.IntValue COMBO_TIME;
    public static final ModConfigSpec.DoubleValue GRAB_REACH;
    public static final ModConfigSpec.DoubleValue DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue SUPER_TAUNT_RADIUS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Peppino movement and actions").push("movement");
        ENABLED = b.comment("Enable the Pizza Tower movement system by default.")
                .define("enabled", true);
        NO_FALL_DAMAGE = b.comment("Peppino never takes fall damage, in any state.")
                .define("noFallDamage", true);
        MACH_BLOCK_BREAKING = b.comment("Mach 3 destroys soft blocks and Mach 1 destroys plants. Off by default so it cannot wreck builds.")
                .define("machBlockBreaking", false);
        PARRY_WINDOW = b.comment("How many ticks after a taunt a parry stays active.")
                .defineInRange("parryWindowTicks", 8, 1, 40);
        COMBO_TIME = b.comment("Ticks before an idle combo drops (Pizza Tower combos are short).")
                .defineInRange("comboTimeTicks", 120, 20, 1200);
        GRAB_REACH = b.comment("How far Peppino can grab.")
                .defineInRange("grabReach", 3.5D, 1.0D, 8.0D);
        DAMAGE_MULTIPLIER = b.comment("Scales all Mach, slam, parry and throw damage.")
                .defineInRange("damageMultiplier", 1.0D, 0.1D, 10.0D);
        SUPER_TAUNT_RADIUS = b.comment("Radius of the screen-clearing Super Taunt.")
                .defineInRange("superTauntRadius", 12.0D, 2.0D, 64.0D);
        b.pop();
        b.comment("Interface").push("hud");
        SHOW_HUD = b.comment("Show the combo meter, Mach meter and parry indicator.")
                .define("showHud", true);
        SHOW_DEBUG = b.comment("Show current state and speed for debugging.")
                .define("showDebug", false);
        b.pop();
        SPEC = b.build();
    }
}
