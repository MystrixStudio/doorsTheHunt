package com.mystrixstudio.doorsthehunt.door;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class DoorRecord {
    private final String id;
    private final String dimension;
    private final BlockPos masterPos;
    private final Direction facing;
    private final int width;
    private final int height;
    private final int depth;
    private DoorState state;
    private boolean locked;

    public DoorRecord(String id, String dimension, BlockPos masterPos, Direction facing, DoorState state, boolean locked) {
        this(id, dimension, masterPos, facing, state, locked,
                DoorStructure.DEFAULT_WIDTH, DoorStructure.DEFAULT_HEIGHT, DoorStructure.DEFAULT_DEPTH);
    }

    public DoorRecord(String id, String dimension, BlockPos masterPos, Direction facing, DoorState state, boolean locked,
                      int width, int height, int depth) {
        this.id = id;
        this.dimension = dimension;
        this.masterPos = masterPos.toImmutable();
        this.facing = facing;
        this.state = state;
        this.locked = locked;
        this.width = width;
        this.height = height;
        this.depth = depth;
    }

    public String id() { return id; }
    public String dimension() { return dimension; }
    public BlockPos masterPos() { return masterPos; }
    public Direction facing() { return facing; }
    public DoorState state() { return state; }
    public boolean locked() { return locked; }
    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public long volume() { return DoorStructure.volume(width, height, depth); }
    public void setState(DoorState state) { this.state = state; }
    public void setLocked(boolean locked) { this.locked = locked; }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", id);
        nbt.putString("dimension", dimension);
        nbt.putLong("pos", masterPos.asLong());
        nbt.putString("facing", facing.asString());
        nbt.putString("state", state.name());
        nbt.putBoolean("locked", locked);
        nbt.putInt("width", width);
        nbt.putInt("height", height);
        nbt.putInt("depth", depth);
        return nbt;
    }

    public static DoorRecord fromNbt(NbtCompound nbt) {
        Direction facing = Direction.byName(nbt.getString("facing"));
        if (facing == null || !facing.getAxis().isHorizontal()) facing = Direction.NORTH;

        DoorState state;
        try {
            state = DoorState.valueOf(nbt.getString("state"));
        } catch (IllegalArgumentException ignored) {
            state = DoorState.CLOSED;
        }

        int width = nbt.getInt("width");
        int height = nbt.getInt("height");
        int depth = nbt.getInt("depth");
        if (!DoorStructure.validDimensions(width, height, depth)) {
            width = DoorStructure.DEFAULT_WIDTH;
            height = DoorStructure.DEFAULT_HEIGHT;
            depth = DoorStructure.DEFAULT_DEPTH;
        }

        return new DoorRecord(
                nbt.getString("id"),
                nbt.getString("dimension"),
                BlockPos.fromLong(nbt.getLong("pos")),
                facing,
                state,
                nbt.getBoolean("locked"),
                width,
                height,
                depth
        );
    }
}
