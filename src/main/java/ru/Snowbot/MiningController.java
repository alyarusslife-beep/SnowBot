package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tick-driven vanilla block mining with gradual camera rotation.
 *
 * The controller only uses the normal client interaction manager. It does not
 * send custom packets, bypass reach checks, or modify the world locally.
 */
public final class MiningController {
    private static BlockPos target;
    private static boolean destroyStarted;
    private static int targetAge;

    private static final double MAX_REACH = 4.5;
    private static final float TURN_STEP_DEGREES = 12.0F;
    private static final float AIM_TOLERANCE_DEGREES = 2.2F;

    private MiningController() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            reset(client);
            return;
        }

        if (target == null || client.level.isEmptyBlock(target)) {
            stopDestroying(client);
            target = SnowDetector.findNearest(client, SnowBotConfig.searchRadius)
                    .map(t -> t.pos().immutable())
                    .orElse(null);
            targetAge = 0;
            if (target == null) return;
        }

        targetAge++;
        Vec3 eye = client.player.getEyePosition();
        Vec3 aimPoint = Vec3.atCenterOf(target);
        if (eye.distanceToSqr(aimPoint) > MAX_REACH * MAX_REACH) {
            stopDestroying(client);
            // No pathfinding is implemented in this stage. Keep the target
            // selected so the next tick can retry if the player moves closer.
            return;
        }

        rotateToward(client, eye, aimPoint);

        HitResult result = client.player.pick(MAX_REACH, 1.0F, false);
        if (!(result instanceof BlockHitResult blockHit)
                || blockHit.getType() != HitResult.Type.BLOCK
                || !blockHit.getBlockPos().equals(target)
                || !isAimedAt(client, eye, aimPoint)) {
            stopDestroying(client);
            return;
        }

        Direction face = blockHit.getDirection();
        if (!destroyStarted) {
            client.gameMode.startDestroyBlock(target, face);
            destroyStarted = true;
        } else {
            client.gameMode.continueDestroyBlock(target, face);
        }
        client.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);

        // A server may deny mining or a block may be protected. Avoid holding
        // a stale target indefinitely; rescan after a short timeout.
        if (targetAge > 20 * 30) {
            stopDestroying(client);
            target = null;
            targetAge = 0;
        }
    }

    private static void rotateToward(Minecraft client, Vec3 eye, Vec3 point) {
        Vec3 delta = point.subtract(eye);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float wantedYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));

        float yaw = approachAngle(client.player.getYRot(), wantedYaw, TURN_STEP_DEGREES);
        float pitch = approach(client.player.getXRot(), wantedPitch, TURN_STEP_DEGREES);
        client.player.setYRot(yaw);
        client.player.setXRot(Math.max(-90.0F, Math.min(90.0F, pitch)));
        client.player.setYHeadRot(yaw);
    }

    private static boolean isAimedAt(Minecraft client, Vec3 eye, Vec3 point) {
        Vec3 delta = point.subtract(eye).normalize();
        double yaw = Math.toRadians(client.player.getYRot());
        double pitch = Math.toRadians(client.player.getXRot());
        Vec3 look = new Vec3(
                -Math.sin(yaw) * Math.cos(pitch),
                -Math.sin(pitch),
                Math.cos(yaw) * Math.cos(pitch)
        );
        double dot = Math.max(-1.0, Math.min(1.0, look.dot(delta)));
        return Math.toDegrees(Math.acos(dot)) <= AIM_TOLERANCE_DEGREES;
    }

    private static float approachAngle(float current, float target, float maxStep) {
        float difference = wrapDegrees(target - current);
        return current + Math.max(-maxStep, Math.min(maxStep, difference));
    }

    private static float approach(float current, float target, float maxStep) {
        return current + Math.max(-maxStep, Math.min(maxStep, target - current));
    }

    private static float wrapDegrees(float value) {
        value %= 360.0F;
        if (value >= 180.0F) value -= 360.0F;
        if (value < -180.0F) value += 360.0F;
        return value;
    }

    private static void stopDestroying(Minecraft client) {
        if (destroyStarted && client.gameMode != null) {
            client.gameMode.stopDestroyBlock();
        }
        destroyStarted = false;
    }

    public static void reset() {
        target = null;
        destroyStarted = false;
        targetAge = 0;
    }

    public static void reset(Minecraft client) {
        stopDestroying(client);
        reset();
    }

    public static BlockPos currentTarget() {
        return target;
    }
}
