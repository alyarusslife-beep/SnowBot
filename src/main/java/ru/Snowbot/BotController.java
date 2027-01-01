package ru.snowbot;

public final class BotController {
    private static boolean enabled = false;

    private BotController() {}

    public static void toggle() {
        enabled = !enabled;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }
}
