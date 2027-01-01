package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** State machine for locating, approaching and interacting with the foreman NPC. */
public final class DeliveryController {
    private enum State { IDLE, APPROACH, INTERACT, WAIT_FOR_RESET }
    private static State state = State.IDLE;
    private static int waitTicks;
    private static int interactAttempts;

    private static final double INTERACT_DISTANCE = 3.15;
    private static final int ACK_TIMEOUT_TICKS = 20 * 25;
    private static final int MAX_INTERACT_ATTEMPTS = 3;

    private DeliveryController() {}

    public static boolean isDelivering() { return state != State.IDLE; }

    public static void tick(Minecraft client) {
        if (client == null || client.player == null || client.level == null || client.gameMode == null) {
            reset(client);
            return;
        }

        if (state == State.IDLE) {
            if (!SalaryTracker.isOverLimit()) return;
            state = State.APPROACH;
            interactAttempts = 0;
        }

        MiningController.reset(client);
        if (state == State.WAIT_FOR_RESET) {
            PathNavigator.stop(client);
            waitTicks++;
            if (SalaryTracker.consumeResetNotice()
                    || (SalaryTracker.getValue() >= 0 && SalaryTracker.getValue() <= SnowBotConfig.salaryThreshold)) {
                state = State.IDLE;
                waitTicks = 0;
                interactAttempts = 0;
            } else if (waitTicks >= ACK_TIMEOUT_TICKS) {
                waitTicks = 0;
                if (interactAttempts < MAX_INTERACT_ATTEMPTS) state = State.APPROACH;
                // After bounded retries, remain safely stopped instead of repeatedly clicking forever.
                else state = State.WAIT_FOR_RESET;
            }
            return;
        }

        Player foreman = findForeman(client);
        if (foreman == null) {
            PathNavigator.stop(client);
            return; // Retry automatically when the named player entity becomes visible.
        }

        double distance = client.player.distanceTo(foreman);
        if (state == State.APPROACH) {
            Vec3 destination = foreman.position();
            if (distance > INTERACT_DISTANCE) {
                PathNavigator.moveTo(client, destination, INTERACT_DISTANCE - 0.25);
                return;
            }
            PathNavigator.stop(client);
            state = State.INTERACT;
            waitTicks = 0;
        }

        if (state == State.INTERACT) {
            if (distance > INTERACT_DISTANCE) {
                state = State.APPROACH;
                return;
            }
            face(client, foreman);
            if (++waitTicks >= 3) {
                client.gameMode.interact(client.player, foreman, InteractionHand.MAIN_HAND);
                client.player.swing(InteractionHand.MAIN_HAND);
                interactAttempts++;
                state = State.WAIT_FOR_RESET;
                waitTicks = 0;
            }
        }
    }

    private static Player findForeman(Minecraft client) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : client.level.players()) {
            if (candidate == client.player) continue;
            if (!SnowBotConfig.npcName.equalsIgnoreCase(candidate.getGameProfile().getName())) continue;
            double distance = client.player.distanceToSqr(candidate);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static void face(Minecraft client, Player target) {
        Vec3 point = target.position().add(0, target.getBbHeight() * 0.55, 0);
        Vec3 delta = point.subtract(client.player.getEyePosition());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        client.player.setYRot(approach(client.player.getYRot(), yaw, 9.0F));
        client.player.setXRot(approach(client.player.getXRot(), pitch, 9.0F));
        client.player.setYHeadRot(client.player.getYRot());
    }

    private static float approach(float current, float target, float step) {
        float delta = (target - current) % 360.0F;
        if (delta >= 180.0F) delta -= 360.0F;
        if (delta < -180.0F) delta += 360.0F;
        return current + Math.max(-step, Math.min(step, delta));
    }

    public static void reset(Minecraft client) {
        if (client != null) PathNavigator.stop(client);
        state = State.IDLE;
        waitTicks = 0;
        interactAttempts = 0;
    }
}
