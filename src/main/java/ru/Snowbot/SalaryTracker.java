package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tracks salary only from text/scoreboard data actually exposed to the client. */
public final class SalaryTracker {
    private static final Pattern SALARY = Pattern.compile(
            "(?iu)(?:зарплата|salary)[\\s:：=\\-]{0,24}([0-9][0-9\\s.,]*)"
    );
    private static final Pattern NUMBER = Pattern.compile("[0-9][0-9\\s.,]*");

    private static volatile int value = -1;
    private static volatile boolean resetNotice;
    private static volatile String source = "не обнаружена";
    private static volatile String lastRaw = "";

    private SalaryTracker() {}

    public static void accept(String raw) {
        accept(raw, "чат / системное сообщение");
    }

    private static void accept(String raw, String detectedBy) {
        if (raw == null || raw.isBlank()) return;
        String text = raw.replace('\u00A0', ' ').replace('\u202F', ' ')
                .replaceAll("§[0-9A-FK-ORa-fk-or]", "");
        Matcher matcher = SALARY.matcher(text);
        if (matcher.find()) {
            String digits = matcher.group(1).replaceAll("\\D", "");
            try {
                int next = Integer.parseInt(digits);
                int previous = value;
                value = next;
                source = detectedBy;
                lastRaw = text;
                if (previous > SnowBotConfig.salaryThreshold && next <= SnowBotConfig.salaryThreshold) {
                    resetNotice = true;
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed or overflowing values.
            }
        }

        String lower = text.toLowerCase(Locale.ROOT);
        if ((lower.contains("зарплат") || lower.contains("salary"))
                && (lower.contains("сброш") || lower.contains("обнул") || lower.contains("reset"))) {
            resetNotice = true;
            value = 0;
            source = detectedBy;
            lastRaw = text;
        }
    }

    /** Polls the vanilla sidebar. A separately rendered custom HUD is not exposed by this API. */
    public static void pollScoreboard(Minecraft client) {
        if (client == null || client.level == null) return;
        Objective objective = client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) return;
        String title = objective.getDisplayName().getString();
        boolean salaryTitle = title.toLowerCase(Locale.ROOT).contains("зарплат")
                || title.toLowerCase(Locale.ROOT).contains("salary");
        var entries = client.level.getScoreboard().listPlayerScores(objective);
        for (PlayerScoreEntry entry : entries) {
            if (entry.isHidden()) continue;
            String line = entry.ownerName().getString();
            if (entry.display() != null) line += " " + entry.display().getString();
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("зарплат") || lower.contains("salary")) {
                Matcher number = NUMBER.matcher(line);
                if (number.find()) accept("Зарплата: " + number.group(), "scoreboard");
                else accept("Зарплата: " + entry.value(), "scoreboard");
                return;
            }
        }
        // Do not guess that an arbitrary scoreboard number is salary just because
        // its title contains the word. Custom scoreboards often contain several stats.
        if (salaryTitle && entries.size() == 1) {
            PlayerScoreEntry only = entries.iterator().next();
            if (!only.isHidden()) accept("Зарплата: " + only.value(), "scoreboard title");
        }
    }

    public static int getValue() { return value; }
    public static boolean isOverLimit() { return value > SnowBotConfig.salaryThreshold; }
    public static String getSource() { return source; }
    public static String getLastRaw() { return lastRaw; }

    public static boolean consumeResetNotice() {
        boolean result = resetNotice;
        resetNotice = false;
        return result;
    }
}
