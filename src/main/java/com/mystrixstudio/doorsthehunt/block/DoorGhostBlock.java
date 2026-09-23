package com.mystrixstudio.doorsthehunt.block;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.door.DoorInteraction;
import com.mystrixstudio.doorsthehunt.door.DoorManager;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class DoorGhostBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    /*
     * Minecraft 1.21.1 IntProperty does not allow a negative minimum.
     * The logical local X remains -3..+3, but it is encoded into block state
     * as 0..6 and decoded whenever the ghost resolves its master.
     */
    public static final IntProperty LOCAL_X = IntProperty.of("local_x", 0, DoorStructure.HALF_WIDTH * 2);
    public static final IntProperty LOCAL_Y = IntProperty.of("local_y", 0, DoorStructure.HEIGHT - 1);
    public static final MapCodec<DoorGhostBlock> CODEC = createCodec(DoorGhostBlock::new);

    public DoorGhostBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState()
                .with(FACING, Direction.NORTH)
                .with(LOCAL_X, encodeLocalX(0))
                .with(LOCAL_Y, 1));
    }

    public static int encodeLocalX(int logicalX) {
        if (logicalX < -DoorStructure.HALF_WIDTH || logicalX > DoorStructure.HALF_WIDTH) {
            throw new IllegalArgumentException("logical local_x out of range: " + logicalX);
        }
        return logicalX + DoorStructure.HALF_WIDTH;
    }

    public static int decodeLocalX(int storedX) {
        return storedX - DoorStructure.HALF_WIDTH;
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOCAL_X, LOCAL_Y);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    public BlockPos getMasterPos(BlockPos pos, BlockState state) {
        int logicalX = decodeLocalX(state.get(LOCAL_X));
        return DoorStructure.masterFromPart(pos, state.get(FACING), logicalX, state.get(LOCAL_Y));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        BlockPos masterPos = getMasterPos(pos, state);
        BlockEntity be = world.getBlockEntity(masterPos);
        if (be instanceof DoorMasterBlockEntity door && !door.isCollisionEnabled()) {
            return VoxelShapes.empty();
        }
        return VoxelShapes.fullCube();
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        return DoorInteraction.use(world, getMasterPos(pos, state), player);
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && player.hasPermissionLevel(2)) {
            BlockPos masterPos = getMasterPos(pos, state);
            BlockEntity be = world.getBlockEntity(masterPos);
            if (be instanceof DoorMasterBlockEntity door && !door.getDoorId().isBlank()) {
                DoorManager.removeById(player.getServer(), door.getDoorId(), false);
            }
        }
        return super.onBreak(world, pos, state, player);
    }
}
