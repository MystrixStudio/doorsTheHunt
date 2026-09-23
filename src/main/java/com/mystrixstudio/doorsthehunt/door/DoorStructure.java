package com.mystrixstudio.doorsthehunt.door;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class DoorStructure {
    public static final int HALF_WIDTH = 3;
    public static final int HEIGHT = 7;
    public static final int DEPTH = 1;

    private DoorStructure() {}

    public static Direction right(Direction facing) {
        return facing.rotateYClockwise();
    }

    public static BlockPos worldPos(BlockPos master, Direction facing, int localX, int localY) {
        Direction right = right(facing);
        return master.add(right.getOffsetX() * localX, localY, right.getOffsetZ() * localX);
    }

    public static BlockPos masterFromPart(BlockPos partPos, Direction facing, int localX, int localY) {
        Direction right = right(facing);
        return partPos.add(-right.getOffsetX() * localX, -localY, -right.getOffsetZ() * localX);
    }

    public static List<Part> parts(BlockPos master, Direction facing) {
        List<Part> parts = new ArrayList<>(49);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                parts.add(new Part(worldPos(master, facing, x, y), x, y));
            }
        }
        return parts;
    }

    public record Part(BlockPos pos, int localX, int localY) {
        public boolean isMaster() {
            return localX == 0 && localY == 0;
        }
    }
}
