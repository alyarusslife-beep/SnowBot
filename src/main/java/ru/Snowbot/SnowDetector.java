package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Finds nearby vanilla snow blocks and snow layers.
 * Search only reads loaded client-world block states.
 */
public final class SnowDetector {
    private SnowDetector() {}

    public record Target(BlockPos pos, Direction face) {}

    public static Optional<Target> findNearest(Minecraft client, int radius) {
        if (client.player == null || client.level == null) return Optional.empty();

        BlockPos origin = client.player.blockPosition();
        int r = Math.max(2, Math.min(32, radius));
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-r, -r, -r),
                origin.offset(r, r, r))) {
            BlockState state = client.level.getBlockState(pos);
            Block block = state.getBlock();

            // Vanilla snow block and snow layer. Powder snow is deliberately excluded:
            // it is a liquid-like hazard and not a normal mineable snow target.
            if (block != Blocks.SNOW_BLOCK && block != Blocks.SNOW) continue;

            double distance = client.player.distanceToSqr(
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos.immutable();
            }
        }

        if (best == null) return Optional.empty();
        return Optional.of(new Target(best, Direction.UP));
    }
}
