package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Small client-side ground navigator for reaching a nearby delivery NPC. */
public final class PathNavigator {
    private static final int SEARCH_RADIUS = 18;
    private static final int MAX_VISITED = 2400;
    private static final int REPLAN_TICKS = 8;

    private static List<BlockPos> path = List.of();
    private static int pathIndex;
    private static int ticksSincePlan;
    private static BlockPos plannedGoal;

    private PathNavigator() {}

    /** Returns true when the player is within stopDistance of the destination. */
    public static boolean moveTo(Minecraft client, Vec3 destination, double stopDistance) {
        if (client.player == null || client.level == null || client.options == null) return false;
        var player = client.player;
        if (player.position().distanceTo(destination) <= stopDistance) {
            stop(client);
            return true;
        }

        BlockPos goalCell = BlockPos.containing(destination);
        ticksSincePlan++;
        if (path.isEmpty() || ticksSincePlan >= REPLAN_TICKS
                || plannedGoal == null || !plannedGoal.equals(goalCell)
                || pathIndex >= path.size()) {
            plan(client, destination, stopDistance);
        }

        if (path.isEmpty()) {
            stopKeys(client);
            return false;
        }

        while (pathIndex < path.size()) {
            BlockPos waypoint = path.get(pathIndex);
            Vec3 point = new Vec3(waypoint.getX() + 0.5, waypoint.getY(), waypoint.getZ() + 0.5);
            double dx = point.x - player.getX();
            double dz = point.z - player.getZ();
            if (dx * dx + dz * dz < 0.20 && Math.abs(point.y - player.getY()) < 0.65) {
                pathIndex++;
            } else break;
        }
        if (pathIndex >= path.size()) {
            stopKeys(client);
            return player.position().distanceTo(destination) <= stopDistance + 0.8;
        }

        BlockPos waypoint = path.get(pathIndex);
        Vec3 point = new Vec3(waypoint.getX() + 0.5, waypoint.getY(), waypoint.getZ() + 0.5);
        face(player, point);
        client.options.keyUp.setDown(true);
        client.options.keyDown.setDown(false);
        client.options.keyLeft.setDown(false);
        client.options.keyRight.setDown(false);
        client.options.keyJump.setDown(waypoint.getY() > player.blockPosition().getY() && player.onGround());
        return false;
    }

    private static void plan(Minecraft client, Vec3 destination, double stopDistance) {
        var player = client.player;
        BlockPos start = player.blockPosition().immutable();
        plannedGoal = BlockPos.containing(destination);
        ticksSincePlan = 0;

        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        open.add(start);
        parent.put(start, start);
        BlockPos found = null;
        int visited = 0;

        while (!open.isEmpty() && visited++ < MAX_VISITED) {
            BlockPos current = open.removeFirst();
            Vec3 center = new Vec3(current.getX() + 0.5, current.getY(), current.getZ() + 0.5);
            if (center.distanceTo(destination) <= stopDistance + 0.35) {
                found = current;
                break;
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int x = current.getX() + direction.getStepX();
                int z = current.getZ() + direction.getStepZ();
                // Try same level first, then one block up/down for ordinary steps and slopes.
                for (int dy : new int[]{0, 1, -1}) {
                    BlockPos next = new BlockPos(x, current.getY() + dy, z);
                    if (parent.containsKey(next) || Math.abs(next.getX() - start.getX()) > SEARCH_RADIUS
                            || Math.abs(next.getZ() - start.getZ()) > SEARCH_RADIUS
                            || Math.abs(next.getY() - start.getY()) > 4 || !standable(client, next)) continue;
                    parent.put(next, current);
                    open.addLast(next);
                }
            }
        }

        if (found == null) {
            path = List.of();
            pathIndex = 0;
            return;
        }
        List<BlockPos> reversed = new ArrayList<>();
        BlockPos cursor = found;
        while (!cursor.equals(start)) {
            reversed.add(cursor);
            cursor = parent.get(cursor);
            if (cursor == null) break;
        }
        Collections.reverse(reversed);
        path = List.copyOf(reversed);
        pathIndex = 0;
    }

    private static boolean standable(Minecraft client, BlockPos feet) {
        var level = client.level;
        var player = client.player;
        BlockPos support = feet.below();
        if (level.getBlockState(support).getCollisionShape(level, support).isEmpty()) return false;
        double dx = feet.getX() + 0.5 - player.getX();
        double dy = feet.getY() - player.getY();
        double dz = feet.getZ() + 0.5 - player.getZ();
        AABB moved = player.getBoundingBox().move(dx, dy, dz);
        return level.noCollision(player, moved);
    }

    private static void face(net.minecraft.world.entity.player.Player player, Vec3 point) {
        Vec3 delta = point.subtract(player.getEyePosition());
        float wantedYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float difference = wrap(wantedYaw - player.getYRot());
        player.setYRot(player.getYRot() + clamp(difference, -10.0F, 10.0F));
        player.setYHeadRot(player.getYRot());
    }

    private static float wrap(float value) {
        value %= 360.0F;
        if (value >= 180.0F) value -= 360.0F;
        if (value < -180.0F) value += 360.0F;
        return value;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void stopKeys(Minecraft client) {
        if (client.options == null) return;
        client.options.keyUp.setDown(false);
        client.options.keyDown.setDown(false);
        client.options.keyLeft.setDown(false);
        client.options.keyRight.setDown(false);
        client.options.keyJump.setDown(false);
    }

    public static void stop(Minecraft client) {
        stopKeys(client);
        path = List.of();
        pathIndex = 0;
        ticksSincePlan = 0;
        plannedGoal = null;
    }
}
