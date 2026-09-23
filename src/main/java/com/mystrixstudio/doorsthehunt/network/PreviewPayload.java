package com.mystrixstudio.doorsthehunt.network;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public record PreviewPayload(byte mode, String doorId, long packedPos, int facingId,
                             int width, int height, int depth) implements CustomPayload {
    public static final byte OFF = 0;
    public static final byte PLACEMENT = 1;
    public static final byte FIXED = 2;

    public static final Id<PreviewPayload> ID = new Id<>(DoorsTheHunt.id("preview"));
    public static final PacketCodec<RegistryByteBuf, PreviewPayload> CODEC =
            PacketCodec.of(PreviewPayload::write, PreviewPayload::read);

    public static PreviewPayload off() {
        return new PreviewPayload(OFF, "", 0L, Direction.NORTH.getId(),
                DoorStructure.DEFAULT_WIDTH, DoorStructure.DEFAULT_HEIGHT, DoorStructure.DEFAULT_DEPTH);
    }

    public static PreviewPayload placement(String id, int width, int height, int depth) {
        return new PreviewPayload(PLACEMENT, id, 0L, Direction.NORTH.getId(), width, height, depth);
    }

    public static PreviewPayload fixed(String id, BlockPos pos, Direction facing, int width, int height, int depth) {
        return new PreviewPayload(FIXED, id, pos.asLong(), facing.getId(), width, height, depth);
    }

    public BlockPos pos() { return BlockPos.fromLong(packedPos); }
    public Direction facing() { return Direction.byId(facingId); }

    private static void write(PreviewPayload payload, RegistryByteBuf buf) {
        buf.writeByte(payload.mode);
        buf.writeString(payload.doorId, 64);
        buf.writeLong(payload.packedPos);
        buf.writeVarInt(payload.facingId);
        buf.writeVarInt(payload.width);
        buf.writeVarInt(payload.height);
        buf.writeVarInt(payload.depth);
    }

    private static PreviewPayload read(RegistryByteBuf buf) {
        return new PreviewPayload(
                buf.readByte(),
                buf.readString(64),
                buf.readLong(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
        );
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
