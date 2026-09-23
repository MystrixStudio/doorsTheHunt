package com.mystrixstudio.doorsthehunt.door;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

public final class DoorStructure {
    public static final int DEFAULT_WIDTH = 7;
    public static final int DEFAULT_HEIGHT = 7;
    public static final int DEFAULT_DEPTH = 1;

    public static final int MAX_WIDTH = 128;
    public static final int MAX_HEIGHT = 128;
    public static final int MAX_DEPTH = 8;
    public static final int MAX_VOLUME = 32_768;

    private DoorStructure() {}

    public static boolean validDimensions(int width, int height, int depth) {
        if (width < 1 || height < 1 || depth < 1) return false;
        if (width > MAX_WIDTH || height > MAX_HEIGHT || depth > MAX_DEPTH) return false;
        return volume(width, height, depth) <= MAX_VOLUME;
    }

    public static long volume(int width, int height, int depth) {
        return (long) width * height * depth;
    }

    /**
     * Bottom-center anchor convention.
     * Odd sizes are perfectly centered. Even sizes use the block immediately
     * left/back from the geometric center, so 62 wide becomes -30..+31.
     */
    public static int minLocal(int size) {
        return -((size - 1) / 2);
    }

    public static int maxLocal(int size) {
        return minLocal(size) + size - 1;
    }

    public static double centerOffset(int size) {
        return (size & 1) == 0 ? 0.5 : 0.0;
    }

    public static Direction right(Direction facing) {
        return facing.rotateYClockwise();
    }

    public static BlockPos worldPos(BlockPos master, Direction facing, int localX, int localY, int localDepth) {
        Direction right = right(facing);
        return master.add(
                right.getOffsetX() * localX + facing.getOffsetX() * localDepth,
                localY,
                right.getOffsetZ() * localX + facing.getOffsetZ() * localDepth
        );
    }

    public static List<Part> parts(BlockPos master, Direction facing, int width, int height, int depth) {
        int volume = (int) volume(width, height, depth);
        List<Part> parts = new ArrayList<>(volume);
        int minX = minLocal(width);
        int maxX = maxLocal(width);
        int minDepth = minLocal(depth);
        int maxDepth = maxLocal(depth);

        for (int localDepth = minDepth; localDepth <= maxDepth; localDepth++) {
            for (int y = 0; y < height; y++) {
                for (int x = minX; x <= maxX; x++) {
                    parts.add(new Part(worldPos(master, facing, x, y, localDepth), x, y, localDepth));
                }
            }
        }
        return parts;
    }

    public static List<Part> parts(DoorRecord record) {
        return parts(record.masterPos(), record.facing(), record.width(), record.height(), record.depth());
    }

    public static boolean contains(DoorRecord record, BlockPos pos) {
        if (pos.getY() < record.masterPos().getY() || pos.getY() >= record.masterPos().getY() + record.height()) {
            return false;
        }

        int dx = pos.getX() - record.masterPos().getX();
        int dz = pos.getZ() - record.masterPos().getZ();
        Direction right = right(record.facing());

        int localX = dx * right.getOffsetX() + dz * right.getOffsetZ();
        int localDepth = dx * record.facing().getOffsetX() + dz * record.facing().getOffsetZ();

        return localX >= minLocal(record.width())
                && localX <= maxLocal(record.width())
                && localDepth >= minLocal(record.depth())
                && localDepth <= maxLocal(record.depth());
    }

    public record Part(BlockPos pos, int localX, int localY, int localDepth) {
        public boolean isMaster() {
            return localX == 0 && localY == 0 && localDepth == 0;
        }

        public boolean isPerimeter(int width, int height, int depth) {
            boolean xEdge = localX == minLocal(width) || localX == maxLocal(width);
            boolean yEdge = localY == 0 || localY == height - 1;
            boolean depthEdge = depth > 1 && (localDepth == minLocal(depth) || localDepth == maxLocal(depth));
            return xEdge || yEdge || depthEdge;
        }
    }
}
