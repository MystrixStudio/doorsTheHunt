package com.mystrixstudio.doorsthehunt.block.entity;

import com.mystrixstudio.doorsthehunt.door.DoorManager;
import com.mystrixstudio.doorsthehunt.door.DoorState;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import com.mystrixstudio.doorsthehunt.sound.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class DoorMasterBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int TRANSITION_TICKS = 18;

    private static final RawAnimation IDLE_CLOSED = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation IDLE_OPEN = RawAnimation.begin().thenLoop("open_idle");
    private static final RawAnimation OPEN = RawAnimation.begin().thenPlay("open");
    private static final RawAnimation CLOSE = RawAnimation.begin().thenPlay("close");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private String doorId = "";
    private DoorState doorState = DoorState.CLOSED;
    private long transitionStartTick;
    private int width = DoorStructure.DEFAULT_WIDTH;
    private int height = DoorStructure.DEFAULT_HEIGHT;
    private int depth = DoorStructure.DEFAULT_DEPTH;
    private boolean collisionApplied = true;

    public DoorMasterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DOOR_MASTER, pos, state);
    }

    public String getDoorId() { return doorId; }
    public DoorState getDoorState() { return doorState; }
    public long getTransitionStartTick() { return transitionStartTick; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDepth() { return depth; }

    public void initialize(String id, DoorState state) {
        initialize(id, state, DoorStructure.DEFAULT_WIDTH, DoorStructure.DEFAULT_HEIGHT, DoorStructure.DEFAULT_DEPTH);
    }

    public void initialize(String id, DoorState state, int width, int height, int depth) {
        this.doorId = id;
        this.doorState = state;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.transitionStartTick = 0L;
        this.collisionApplied = initialCollisionFor(state);
        sync();
    }

    public boolean open() {
        if (world == null || world.isClient || doorState == DoorState.OPEN || doorState == DoorState.OPENING) return false;

        doorState = DoorState.OPENING;
        transitionStartTick = world.getTime();
        triggerAnim("door_controller", "open_trigger");
        world.playSound(null, getSoundOrigin(), ModSounds.DOOR_OPEN, SoundCategory.BLOCKS, 1.0F, 1.0F);
        DoorManager.updateState(world.getServer(), doorId, doorState);
        sync();
        return true;
    }

    public boolean close() {
        if (world == null || world.isClient || doorState == DoorState.CLOSED || doorState == DoorState.CLOSING) return false;

        doorState = DoorState.CLOSING;
        transitionStartTick = world.getTime();
        triggerAnim("door_controller", "close_trigger");
        world.playSound(null, getSoundOrigin(), ModSounds.DOOR_CLOSE, SoundCategory.BLOCKS, 1.0F, 1.0F);
        DoorManager.updateState(world.getServer(), doorId, doorState);
        sync();
        return true;
    }

    public void playSoundTest(boolean opening) {
        if (world == null || world.isClient) return;

        world.playSound(
                null,
                getSoundOrigin(),
                opening ? ModSounds.DOOR_OPEN : ModSounds.DOOR_CLOSE,
                SoundCategory.BLOCKS,
                1.0F,
                1.0F
        );
    }

    public BlockPos getSoundOrigin() {
        Direction facing = getCachedState().contains(com.mystrixstudio.doorsthehunt.block.DoorMasterBlock.FACING)
                ? getCachedState().get(com.mystrixstudio.doorsthehunt.block.DoorMasterBlock.FACING)
                : Direction.NORTH;

        // Play from the visual/geometric center of the door instead of the
        // bottom master block. This makes the fixed 64-block sound radius
        // surround the full 62x52 hangar door naturally.
        int localY = Math.max(0, (height - 1) / 2);
        int localX = (DoorStructure.minLocal(width) + DoorStructure.maxLocal(width)) / 2;
        int localDepth = (DoorStructure.minLocal(depth) + DoorStructure.maxLocal(depth)) / 2;

        return DoorStructure.worldPos(pos, facing, localX, localY, localDepth);
    }

    public boolean isCollisionEnabled() {
        if (world == null) return collisionApplied;

        double progress = Math.min(1.0,
                Math.max(0.0, (world.getTime() - transitionStartTick) / (double) TRANSITION_TICKS));

        return switch (doorState) {
            case CLOSED -> true;
            case OPEN -> false;
            case OPENING -> progress < 0.60;
            case CLOSING -> progress >= 0.40;
        };
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, DoorMasterBlockEntity door) {
        if (world.isClient) return;

        boolean desiredCollision = door.isCollisionEnabled();
        if (desiredCollision != door.collisionApplied) {
            DoorManager.applyCollisionState(world.getServer(), door.doorId, desiredCollision);
            door.collisionApplied = desiredCollision;
            door.sync();
        }

        if (door.doorState != DoorState.OPENING && door.doorState != DoorState.CLOSING) return;
        if (world.getTime() - door.transitionStartTick < TRANSITION_TICKS) return;

        door.doorState = door.doorState == DoorState.OPENING ? DoorState.OPEN : DoorState.CLOSED;
        DoorManager.updateState(world.getServer(), door.doorId, door.doorState);

        boolean finalCollision = door.doorState == DoorState.CLOSED;
        if (finalCollision != door.collisionApplied) {
            DoorManager.applyCollisionState(world.getServer(), door.doorId, finalCollision);
            door.collisionApplied = finalCollision;
        }

        door.sync();
    }

    private static boolean initialCollisionFor(DoorState state) {
        return switch (state) {
            case CLOSED, OPENING -> true;
            case OPEN, CLOSING -> false;
        };
    }

    private PlayState animationPredicate(AnimationState<DoorMasterBlockEntity> animationState) {
        if (doorState == DoorState.OPEN || doorState == DoorState.OPENING) {
            animationState.getController().setAnimation(IDLE_OPEN);
        } else {
            animationState.getController().setAnimation(IDLE_CLOSED);
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "door_controller", 0, this::animationPredicate)
                .triggerableAnim("open_trigger", OPEN)
                .triggerableAnim("close_trigger", CLOSE));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putString("DoorId", doorId);
        nbt.putString("DoorState", doorState.name());
        nbt.putLong("TransitionStart", transitionStartTick);
        nbt.putInt("Width", width);
        nbt.putInt("Height", height);
        nbt.putInt("Depth", depth);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);

        doorId = nbt.getString("DoorId");
        transitionStartTick = nbt.getLong("TransitionStart");

        try {
            doorState = DoorState.valueOf(nbt.getString("DoorState"));
        } catch (IllegalArgumentException ignored) {
            doorState = DoorState.CLOSED;
        }

        int savedWidth = nbt.getInt("Width");
        int savedHeight = nbt.getInt("Height");
        int savedDepth = nbt.getInt("Depth");
        if (DoorStructure.validDimensions(savedWidth, savedHeight, savedDepth)) {
            width = savedWidth;
            height = savedHeight;
            depth = savedDepth;
        } else {
            width = DoorStructure.DEFAULT_WIDTH;
            height = DoorStructure.DEFAULT_HEIGHT;
            depth = DoorStructure.DEFAULT_DEPTH;
        }

        collisionApplied = initialCollisionFor(doorState);
    }

    @Override
    public @Nullable BlockEntityUpdateS2CPacket toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    private void sync() {
        markDirty();
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.getChunkManager().markForUpdate(pos);
            serverWorld.updateListeners(pos, getCachedState(), getCachedState(), 3);
        }
    }
}
