package com.mystrixstudio.doorsthehunt.door;

import com.mystrixstudio.doorsthehunt.block.DoorGhostBlock;
import com.mystrixstudio.doorsthehunt.block.DoorMasterBlock;
import com.mystrixstudio.doorsthehunt.block.ModBlocks;
import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.persistence.DoorRegistryState;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class DoorManager {
    private DoorManager() {}

    public record OperationResult(boolean success, String message) {}

    public static DoorRegistryState state(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(DoorRegistryState.TYPE, DoorRegistryState.SAVE_KEY);
    }

    public static boolean isValidId(String id) {
        return id != null && id.length() <= 64 && Identifier.tryParse(id) != null;
    }

    public static DoorRecord get(MinecraftServer server, String id) {
        return state(server).doors().get(id);
    }

    public static Collection<DoorRecord> all(MinecraftServer server) {
        return List.copyOf(state(server).values());
    }

    public static OperationResult create(MinecraftServer server, ServerWorld world, String id, BlockPos master,
                                         Direction facing, boolean force) {
        return create(server, world, id, master, facing,
                DoorStructure.DEFAULT_WIDTH, DoorStructure.DEFAULT_HEIGHT, DoorStructure.DEFAULT_DEPTH, force);
    }

    public static OperationResult create(MinecraftServer server, ServerWorld world, String id, BlockPos master,
                                         Direction facing, int width, int height, int depth, boolean force) {
        if (!isValidId(id)) {
            return new OperationResult(false, "ID inválido. Usa un identificador tipo hangar_01 o thehunt:hangar_01 (máx. 64).");
        }
        if (!DoorStructure.validDimensions(width, height, depth)) {
            return new OperationResult(false,
                    "Tamaño inválido. Máximos: " + DoorStructure.MAX_WIDTH + "x" + DoorStructure.MAX_HEIGHT + "x"
                            + DoorStructure.MAX_DEPTH + ", volumen máximo " + DoorStructure.MAX_VOLUME + " bloques.");
        }
        if (state(server).doors().containsKey(id)) {
            return new OperationResult(false, "Ya existe una puerta con ID '" + id + "'.");
        }
        if (!facing.getAxis().isHorizontal()) facing = Direction.NORTH;

        if (!force) {
            List<BlockPos> blocked = blockedPositions(world, master, facing, width, height, depth);
            if (!blocked.isEmpty()) {
                BlockPos first = blocked.getFirst();
                return new OperationResult(false,
                        "Espacio bloqueado en " + first.getX() + " " + first.getY() + " " + first.getZ()
                                + " (" + blocked.size() + " bloque(s) ocupados).");
            }
        }

        List<BlockPos> changed = new ArrayList<>();
        try {
            for (DoorStructure.Part part : DoorStructure.parts(master, facing, width, height, depth)) {
                BlockState newState = expectedState(part, facing, true);
                if (!world.setBlockState(part.pos(), newState, Block.NOTIFY_ALL | Block.FORCE_STATE)) {
                    throw new IllegalStateException("No se pudo colocar " + part.pos());
                }
                changed.add(part.pos());
            }

            if (!(world.getBlockEntity(master) instanceof DoorMasterBlockEntity be)) {
                throw new IllegalStateException("No se creó el BlockEntity master.");
            }
            be.initialize(id, DoorState.CLOSED, width, height, depth);

            DoorRecord record = new DoorRecord(
                    id,
                    world.getRegistryKey().getValue().toString(),
                    master,
                    facing,
                    DoorState.CLOSED,
                    false,
                    width,
                    height,
                    depth
            );

            DoorRegistryState data = state(server);
            data.doors().put(id, record);
            data.markDirty();

            return new OperationResult(true,
                    "Puerta '" + id + "' creada en " + pos(master)
                            + " mirando " + facing.asString().toUpperCase(Locale.ROOT)
                            + " | tamaño " + width + "x" + height + "x" + depth
                            + " | " + record.volume() + " bloques.");
        } catch (RuntimeException ex) {
            for (BlockPos p : changed) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.FORCE_STATE);
            }
            return new OperationResult(false, "No se pudo crear la puerta: " + ex.getMessage());
        }
    }

    private static BlockState expectedState(DoorStructure.Part part, Direction facing, boolean colliding) {
        if (part.isMaster()) {
            return ModBlocks.DOOR_MASTER.getDefaultState().with(DoorMasterBlock.FACING, facing);
        }

        return ModBlocks.DOOR_GHOST.getDefaultState()
                .with(DoorGhostBlock.FACING, facing)
                .with(DoorGhostBlock.COLLIDING, colliding);
    }

    public static List<BlockPos> blockedPositions(ServerWorld world, BlockPos master, Direction facing,
                                                   int width, int height, int depth) {
        List<BlockPos> blocked = new ArrayList<>();
        for (DoorStructure.Part part : DoorStructure.parts(master, facing, width, height, depth)) {
            BlockState state = world.getBlockState(part.pos());
            if (!state.isAir() && !state.isReplaceable()) {
                blocked.add(part.pos());
            }
        }
        return blocked;
    }

    public static DoorRecord findByPart(MinecraftServer server, ServerWorld world, BlockPos pos) {
        String dimension = world.getRegistryKey().getValue().toString();
        for (DoorRecord record : state(server).values()) {
            if (!record.dimension().equals(dimension)) continue;
            if (DoorStructure.contains(record, pos)) return record;
        }
        return null;
    }

    public static OperationResult validate(MinecraftServer server, String id) {
        DoorRecord record = get(server, id);
        if (record == null) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        ServerWorld world = resolveWorld(server, record);
        if (world == null) return new OperationResult(false, "No existe la dimensión guardada para '" + id + "'.");

        world.getChunk(record.masterPos());
        List<String> issues = new ArrayList<>();
        boolean stableState = record.state() == DoorState.OPEN || record.state() == DoorState.CLOSED;
        boolean expectedCollision = record.state() != DoorState.OPEN;

        for (DoorStructure.Part part : DoorStructure.parts(record)) {
            BlockState actual = world.getBlockState(part.pos());

            if (part.isMaster()) {
                if (!actual.isOf(ModBlocks.DOOR_MASTER)) {
                    issues.add("master ausente en " + pos(part.pos()));
                    continue;
                }
                if (actual.get(DoorMasterBlock.FACING) != record.facing()) {
                    issues.add("facing incorrecto en master");
                }
                if (!(world.getBlockEntity(part.pos()) instanceof DoorMasterBlockEntity be)) {
                    issues.add("BlockEntity master ausente");
                } else {
                    if (!id.equals(be.getDoorId())) issues.add("ID del master no coincide ('" + be.getDoorId() + "')");
                    if (be.getWidth() != record.width() || be.getHeight() != record.height() || be.getDepth() != record.depth()) {
                        issues.add("dimensiones del master no coinciden");
                    }
                }
            } else {
                if (!actual.isOf(ModBlocks.DOOR_GHOST)) {
                    issues.add("ghost ausente en " + pos(part.pos()));
                    continue;
                }
                if (actual.get(DoorGhostBlock.FACING) != record.facing()) {
                    issues.add("ghost con facing incorrecto en " + pos(part.pos()));
                }
                if (stableState && actual.get(DoorGhostBlock.COLLIDING) != expectedCollision) {
                    issues.add("ghost con colisión incorrecta en " + pos(part.pos()));
                }
            }

            if (issues.size() >= 8) break;
        }

        if (issues.isEmpty()) {
            return new OperationResult(true,
                    "Puerta '" + id + "' válida: " + record.width() + "x" + record.height() + "x" + record.depth()
                            + " | " + record.volume() + " partes lógicas.");
        }

        return new OperationResult(false,
                "Puerta '" + id + "' inconsistente: " + String.join("; ", issues)
                        + (issues.size() >= 8 ? "; ..." : ""));
    }

    public static OperationResult repair(MinecraftServer server, String id) {
        DoorRecord record = get(server, id);
        if (record == null) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        ServerWorld world = resolveWorld(server, record);
        if (world == null) return new OperationResult(false, "No existe la dimensión guardada para '" + id + "'.");

        world.getChunk(record.masterPos());

        for (DoorStructure.Part part : DoorStructure.parts(record)) {
            BlockState current = world.getBlockState(part.pos());
            if (isExpectedPart(current, part, record)) continue;

            if (!current.isAir() && !current.isReplaceable() && !ModBlocks.isDoorPart(current)) {
                return new OperationResult(false,
                        "No se reparó '" + id + "': hay un bloque ajeno en " + pos(part.pos()) + ".");
            }
        }

        boolean colliding = record.state() != DoorState.OPEN;
        int repaired = 0;

        for (DoorStructure.Part part : DoorStructure.parts(record)) {
            BlockState current = world.getBlockState(part.pos());
            if (isExpectedPart(current, part, record)) {
                if (!part.isMaster()
                        && (record.state() == DoorState.OPEN || record.state() == DoorState.CLOSED)
                        && current.get(DoorGhostBlock.COLLIDING) != colliding) {
                    world.setBlockState(part.pos(), current.with(DoorGhostBlock.COLLIDING, colliding),
                            Block.NOTIFY_ALL | Block.FORCE_STATE);
                    repaired++;
                }
                continue;
            }

            world.setBlockState(part.pos(), expectedState(part, record.facing(), colliding),
                    Block.NOTIFY_ALL | Block.FORCE_STATE);
            repaired++;
        }

        if (!(world.getBlockEntity(record.masterPos()) instanceof DoorMasterBlockEntity be)) {
            return new OperationResult(false,
                    "Los bloques fueron reparados, pero no se pudo reconstruir el BlockEntity master.");
        }

        if (!id.equals(be.getDoorId())
                || be.getDoorState() != record.state()
                || be.getWidth() != record.width()
                || be.getHeight() != record.height()
                || be.getDepth() != record.depth()) {
            be.initialize(id, record.state(), record.width(), record.height(), record.depth());
        }

        return new OperationResult(true,
                "Puerta '" + id + "' reparada. Partes reconstruidas/ajustadas: " + repaired + ".");
    }

    private static boolean isExpectedPart(BlockState state, DoorStructure.Part part, DoorRecord record) {
        if (part.isMaster()) {
            return state.isOf(ModBlocks.DOOR_MASTER)
                    && state.get(DoorMasterBlock.FACING) == record.facing();
        }

        return state.isOf(ModBlocks.DOOR_GHOST)
                && state.get(DoorGhostBlock.FACING) == record.facing();
    }

    public static int applyCollisionState(MinecraftServer server, String id, boolean colliding) {
        DoorRecord record = get(server, id);
        if (record == null) return 0;

        ServerWorld world = resolveWorld(server, record);
        if (world == null) return 0;

        int changed = 0;
        for (DoorStructure.Part part : DoorStructure.parts(record)) {
            if (part.isMaster()) continue;

            BlockState state = world.getBlockState(part.pos());
            if (!state.isOf(ModBlocks.DOOR_GHOST)) continue;
            if (state.get(DoorGhostBlock.COLLIDING) == colliding) continue;

            world.setBlockState(part.pos(), state.with(DoorGhostBlock.COLLIDING, colliding),
                    Block.NOTIFY_ALL | Block.FORCE_STATE);
            changed++;
        }
        return changed;
    }

    public static OperationResult setOpen(MinecraftServer server, String id, boolean open) {
        DoorRecord record = get(server, id);
        if (record == null) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        ServerWorld world = resolveWorld(server, record);
        if (world == null) return new OperationResult(false, "No existe la dimensión guardada para '" + id + "'.");

        world.getChunk(record.masterPos());
        if (!(world.getBlockEntity(record.masterPos()) instanceof DoorMasterBlockEntity be)) {
            return new OperationResult(false,
                    "El master de '" + id + "' no existe en " + pos(record.masterPos())
                            + ". Usa /puerta repair " + id + ".");
        }

        boolean changed = open ? be.open() : be.close();
        return new OperationResult(
                true,
                changed
                        ? (open ? "Abriendo '" : "Cerrando '") + id + "'."
                        : "La puerta '" + id + "' ya está en ese estado/transición."
        );
    }

    public static OperationResult toggle(MinecraftServer server, String id) {
        DoorRecord record = get(server, id);
        if (record == null) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        boolean openSide = record.state() == DoorState.OPEN || record.state() == DoorState.OPENING;
        return setOpen(server, id, !openSide);
    }

    public static OperationResult removeById(MinecraftServer server, String id, boolean reportMissing) {
        if (server == null) return new OperationResult(false, "Servidor no disponible.");

        DoorRegistryState data = state(server);
        DoorRecord record = data.doors().get(id);
        if (record == null) return new OperationResult(!reportMissing, "No existe la puerta '" + id + "'.");

        ServerWorld world = resolveWorld(server, record);
        if (world != null) {
            world.getChunk(record.masterPos());
            for (DoorStructure.Part part : DoorStructure.parts(record)) {
                BlockState bs = world.getBlockState(part.pos());
                if (ModBlocks.isDoorPart(bs)) {
                    world.setBlockState(part.pos(), Blocks.AIR.getDefaultState(),
                            Block.NOTIFY_ALL | Block.FORCE_STATE);
                }
            }
        }

        data.doors().remove(id);
        data.groups().values().forEach(set -> set.remove(id));
        data.markDirty();
        return new OperationResult(true, "Puerta '" + id + "' eliminada.");
    }

    public static void updateState(MinecraftServer server, String id, DoorState state) {
        if (server == null || id == null || id.isBlank()) return;

        DoorRegistryState data = state(server);
        DoorRecord record = data.doors().get(id);
        if (record == null) return;

        record.setState(state);
        data.markDirty();
    }

    public static OperationResult setLocked(MinecraftServer server, String id, boolean locked) {
        DoorRegistryState data = state(server);
        DoorRecord record = data.doors().get(id);
        if (record == null) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        record.setLocked(locked);
        data.markDirty();
        return new OperationResult(true,
                "Puerta '" + id + "' " + (locked ? "bloqueada" : "desbloqueada") + ".");
    }

    public static ServerWorld resolveWorld(MinecraftServer server, DoorRecord record) {
        Identifier id = Identifier.tryParse(record.dimension());
        if (id == null) return null;

        RegistryKey<World> key = RegistryKey.of(RegistryKeys.WORLD, id);
        return server.getWorld(key);
    }

    public static OperationResult createGroup(MinecraftServer server, String group) {
        if (!isValidId(group)) return new OperationResult(false, "ID de grupo inválido.");

        DoorRegistryState data = state(server);
        if (data.groups().containsKey(group)) return new OperationResult(false, "El grupo ya existe.");

        data.groups().put(group, new java.util.LinkedHashSet<>());
        data.markDirty();
        return new OperationResult(true, "Grupo '" + group + "' creado.");
    }

    public static OperationResult deleteGroup(MinecraftServer server, String group) {
        DoorRegistryState data = state(server);
        if (data.groups().remove(group) == null) return new OperationResult(false, "No existe el grupo '" + group + "'.");

        data.markDirty();
        return new OperationResult(true, "Grupo '" + group + "' eliminado.");
    }

    public static OperationResult addToGroup(MinecraftServer server, String group, String id) {
        DoorRegistryState data = state(server);
        if (!data.doors().containsKey(id)) return new OperationResult(false, "No existe la puerta '" + id + "'.");

        Set<String> members = data.groups().get(group);
        if (members == null) return new OperationResult(false, "No existe el grupo '" + group + "'.");

        members.add(id);
        data.markDirty();
        return new OperationResult(true, "Añadida '" + id + "' a '" + group + "'.");
    }

    public static OperationResult removeFromGroup(MinecraftServer server, String group, String id) {
        DoorRegistryState data = state(server);
        Set<String> members = data.groups().get(group);
        if (members == null) return new OperationResult(false, "No existe el grupo '" + group + "'.");
        if (!members.remove(id)) return new OperationResult(false, "'" + id + "' no pertenece al grupo.");

        data.markDirty();
        return new OperationResult(true, "Eliminada '" + id + "' de '" + group + "'.");
    }

    public static OperationResult setGroupOpen(MinecraftServer server, String group, boolean open) {
        Set<String> members = state(server).groups().get(group);
        if (members == null) return new OperationResult(false, "No existe el grupo '" + group + "'.");

        int ok = 0;
        for (String id : List.copyOf(members)) {
            if (setOpen(server, id, open).success()) ok++;
        }

        return new OperationResult(true,
                (open ? "Abriendo " : "Cerrando ") + ok + " puerta(s) del grupo '" + group + "'.");
    }

    private static String pos(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }
}
