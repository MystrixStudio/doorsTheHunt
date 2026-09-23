package com.mystrixstudio.doorsthehunt.block;

import com.mystrixstudio.doorsthehunt.door.DoorInteraction;
import com.mystrixstudio.doorsthehunt.door.DoorManager;
import com.mystrixstudio.doorsthehunt.door.DoorRecord;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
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

    // Legacy compact coordinates are retained in the state schema for world compatibility,
    // but dynamic doors no longer rely on them to find their master.
    public static final IntProperty LOCAL_X = IntProperty.of("local_x", 0, 6);
    public static final IntProperty LOCAL_Y = IntProperty.of("local_y", 0, 6);
    public static final BooleanProperty COLLIDING = BooleanProperty.of("colliding");
    public static final MapCodec<DoorGhostBlock> CODEC = createCodec(DoorGhostBlock::new);

    public DoorGhostBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState()
                .with(FACING, Direction.NORTH)
                .with(LOCAL_X, 3)
                .with(LOCAL_Y, 1)
                .with(COLLIDING, true));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOCAL_X, LOCAL_Y, COLLIDING);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(COLLIDING) ? VoxelShapes.fullCube() : VoxelShapes.empty();
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        return DoorInteraction.use(world, pos, player);
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && player.hasPermissionLevel(2) && world instanceof ServerWorld serverWorld) {
            DoorRecord record = DoorManager.findByPart(player.getServer(), serverWorld, pos);
            if (record != null) {
                DoorManager.removeById(player.getServer(), record.id(), false);
            }
        }
        return super.onBreak(world, pos, state, player);
    }
}
