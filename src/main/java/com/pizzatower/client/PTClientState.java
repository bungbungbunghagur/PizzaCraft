package com.pizzatower.client;

/**
 * Data the server sends back to the client. Kept free of Minecraft classes so the
 * packet handler is safe to load on a dedicated server.
 */
public final class PTClientState {
    public static boolean peppinoMode = true;
    public static int combo;
    public static int comboTicks;
    public static boolean superReady;
    public static int grabbedId = -1;
    public static int parryFlash;
    public static int superTauntFlash;

    private PTClientState() {
    }

    public static void accept(int combo, int comboTicks, boolean superReady, int grabbedId) {
        PTClientState.combo = combo;
        PTClientState.comboTicks = comboTicks;
        PTClientState.superReady = superReady;
        PTClientState.grabbedId = grabbedId;
    }

    public static void reset() {
        combo = 0;
        comboTicks = 0;
        superReady = false;
        grabbedId = -1;
        parryFlash = 0;
        superTauntFlash = 0;
    }
}
