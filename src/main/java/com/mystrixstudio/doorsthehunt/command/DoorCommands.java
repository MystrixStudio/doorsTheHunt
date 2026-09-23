package com.mystrixstudio.doorsthehunt.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mystrixstudio.doorsthehunt.door.DoorManager;
import com.mystrixstudio.doorsthehunt.door.DoorRecord;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.network.DoorNetworking;
import com.mystrixstudio.doorsthehunt.network.PreviewPayload;
import com.mystrixstudio.doorsthehunt.placement.DoorPlacementSessions;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class DoorCommands {
    private DoorCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            var root = dispatcher.register(buildRoot());
            dispatcher.register(literal("door").requires(s -> s.hasPermissionLevel(2)).redirect(root));
        });
    }

    private static LiteralArgumentBuilder<ServerCommandSource> buildRoot() {
        return literal("puerta")
                .requires(source -> source.hasPermissionLevel(2))

                .then(literal("create")
                        .then(idArgument("id")
                                .executes(ctx -> startPlacement(
                                        ctx,
                                        id(ctx),
                                        DoorStructure.DEFAULT_WIDTH,
                                        DoorStructure.DEFAULT_HEIGHT,
                                        DoorStructure.DEFAULT_DEPTH))
                                .then(literal("size")
                                        .then(argument("width", IntegerArgumentType.integer(1, DoorStructure.MAX_WIDTH))
                                                .then(argument("height", IntegerArgumentType.integer(1, DoorStructure.MAX_HEIGHT))
                                                        .executes(ctx -> startPlacement(
                                                                ctx,
                                                                id(ctx),
                                                                IntegerArgumentType.getInteger(ctx, "width"),
                                                                IntegerArgumentType.getInteger(ctx, "height"),
                                                                1))
                                                        .then(argument("depth", IntegerArgumentType.integer(1, DoorStructure.MAX_DEPTH))
                                                                .executes(ctx -> startPlacement(
                                                                        ctx,
                                                                        id(ctx),
                                                                        IntegerArgumentType.getInteger(ctx, "width"),
                                                                        IntegerArgumentType.getInteger(ctx, "height"),
                                                                        IntegerArgumentType.getInteger(ctx, "depth")))))))))

                .then(literal("cancel").executes(DoorCommands::cancelPlacement))

                .then(literal("createat")
                        .then(createAtTree(false)))

                .then(literal("forcecreateat")
                        .then(createAtTree(true)))

                .then(literal("open").then(doorArgument().executes(ctx -> doorOperation(ctx, true))))
                .then(literal("close").then(doorArgument().executes(ctx -> doorOperation(ctx, false))))
                .then(literal("toggle").then(doorArgument().executes(DoorCommands::toggle)))
                .then(literal("delete").then(doorArgument().executes(DoorCommands::delete)))
                .then(literal("lock").then(doorArgument().executes(ctx -> lock(ctx, true))))
                .then(literal("unlock").then(doorArgument().executes(ctx -> lock(ctx, false))))
                .then(literal("info").then(doorArgument().executes(DoorCommands::info)))
                .then(literal("list").executes(DoorCommands::list))
                .then(literal("tp").then(doorArgument().executes(DoorCommands::teleport)))
                .then(literal("center").then(doorArgument().executes(DoorCommands::center)))
                .then(literal("validate").then(doorArgument().executes(DoorCommands::validate)))
                .then(literal("repair").then(doorArgument().executes(DoorCommands::repair)))
                .then(literal("soundtest")
                        .then(doorArgument()
                                .then(literal("open").executes(ctx -> soundTest(ctx, true)))
                                .then(literal("close").executes(ctx -> soundTest(ctx, false)))))

                .then(literal("preview")
                        .then(literal("off").executes(DoorCommands::previewOff))
                        .then(doorArgument().executes(DoorCommands::previewDoor)))

                .then(literal("group")
                        .then(literal("create").then(groupArgument().executes(DoorCommands::groupCreate)))
                        .then(literal("delete").then(groupArgument().executes(DoorCommands::groupDelete)))
                        .then(literal("add").then(groupArgument().then(doorArgument().executes(DoorCommands::groupAdd))))
                        .then(literal("remove").then(groupArgument().then(doorArgument().executes(DoorCommands::groupRemove))))
                        .then(literal("open").then(groupArgument().executes(ctx -> groupSet(ctx, true))))
                        .then(literal("close").then(groupArgument().executes(ctx -> groupSet(ctx, false))))
                        .then(literal("info").then(groupArgument().executes(DoorCommands::groupInfo)))
                        .then(literal("list").executes(DoorCommands::groupList)));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Identifier> createAtTree(boolean force) {
        return idArgument("id")
                .then(argument("pos", BlockPosArgumentType.blockPos())
                        .executes(ctx -> createAt(
                                ctx, force, null,
                                DoorStructure.DEFAULT_WIDTH,
                                DoorStructure.DEFAULT_HEIGHT,
                                DoorStructure.DEFAULT_DEPTH))

                        .then(argument("facing", StringArgumentType.word())
                                .suggests(DoorCommands::suggestDirections)
                                .executes(ctx -> createAt(
                                        ctx,
                                        force,
                                        StringArgumentType.getString(ctx, "facing"),
                                        DoorStructure.DEFAULT_WIDTH,
                                        DoorStructure.DEFAULT_HEIGHT,
                                        DoorStructure.DEFAULT_DEPTH)))

                        .then(literal("size")
                                .then(argument("width", IntegerArgumentType.integer(1, DoorStructure.MAX_WIDTH))
                                        .then(argument("height", IntegerArgumentType.integer(1, DoorStructure.MAX_HEIGHT))
                                                .executes(ctx -> createAt(
                                                        ctx,
                                                        force,
                                                        null,
                                                        IntegerArgumentType.getInteger(ctx, "width"),
                                                        IntegerArgumentType.getInteger(ctx, "height"),
                                                        1))
                                                .then(argument("depth", IntegerArgumentType.integer(1, DoorStructure.MAX_DEPTH))
                                                        .executes(ctx -> createAt(
                                                                ctx,
                                                                force,
                                                                null,
                                                                IntegerArgumentType.getInteger(ctx, "width"),
                                                                IntegerArgumentType.getInteger(ctx, "height"),
                                                                IntegerArgumentType.getInteger(ctx, "depth")))
                                                        .then(argument("facing", StringArgumentType.word())
                                                                .suggests(DoorCommands::suggestDirections)
                                                                .executes(ctx -> createAt(
                                                                        ctx,
                                                                        force,
                                                                        StringArgumentType.getString(ctx, "facing"),
                                                                        IntegerArgumentType.getInteger(ctx, "width"),
                                                                        IntegerArgumentType.getInteger(ctx, "height"),
                                                                        IntegerArgumentType.getInteger(ctx, "depth")))))))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Identifier> idArgument(String name) {
        return argument(name, IdentifierArgumentType.identifier());
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Identifier> doorArgument() {
        return idArgument("id").suggests(DoorCommands::suggestDoorIds);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Identifier> groupArgument() {
        return idArgument("group").suggests(DoorCommands::suggestGroups);
    }

    private static int startPlacement(CommandContext<ServerCommandSource> ctx, String id,
                                      int width, int height, int depth)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return reply(ctx, DoorPlacementSessions.start(
                ctx.getSource().getPlayerOrThrow(), id, width, height, depth));
    }

    private static int cancelPlacement(CommandContext<ServerCommandSource> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
        DoorPlacementSessions.cancel(player);
        ctx.getSource().sendFeedback(() -> Text.literal("Modo colocación cancelado."), false);
        return 1;
    }

    private static int createAt(CommandContext<ServerCommandSource> ctx, boolean force, String facingRaw,
                                int width, int height, int depth)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String id = id(ctx);
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();

        Direction facing = facingRaw == null
                ? player.getHorizontalFacing()
                : Direction.byName(facingRaw.toLowerCase(Locale.ROOT));

        if (facing == null || !facing.getAxis().isHorizontal()) {
            return error(ctx, "Facing debe ser north, south, east o west.");
        }

        return reply(ctx, DoorManager.create(
                ctx.getSource().getServer(),
                ctx.getSource().getWorld(),
                id,
                pos,
                facing,
                width,
                height,
                depth,
                force
        ));
    }

    private static int doorOperation(CommandContext<ServerCommandSource> ctx, boolean open) {
        return reply(ctx, DoorManager.setOpen(ctx.getSource().getServer(), id(ctx), open));
    }

    private static int toggle(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.toggle(ctx.getSource().getServer(), id(ctx)));
    }

    private static int delete(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.removeById(ctx.getSource().getServer(), id(ctx), true));
    }

    private static int lock(CommandContext<ServerCommandSource> ctx, boolean locked) {
        return reply(ctx, DoorManager.setLocked(ctx.getSource().getServer(), id(ctx), locked));
    }

    private static int validate(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.validate(ctx.getSource().getServer(), id(ctx)));
    }

    private static int repair(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.repair(ctx.getSource().getServer(), id(ctx)));
    }

    private static int soundTest(CommandContext<ServerCommandSource> ctx, boolean opening) {
        DoorRecord record = DoorManager.get(ctx.getSource().getServer(), id(ctx));
        if (record == null) return error(ctx, "No existe esa puerta.");

        ServerWorld world = DoorManager.resolveWorld(ctx.getSource().getServer(), record);
        if (world == null) return error(ctx, "Dimensión no disponible.");

        world.getChunk(record.masterPos());
        if (!(world.getBlockEntity(record.masterPos()) instanceof DoorMasterBlockEntity door)) {
            return error(ctx, "El master de la puerta no está disponible. Usa /puerta repair " + record.id());
        }

        door.playSoundTest(opening);
        BlockPos origin = door.getSoundOrigin();
        ctx.getSource().sendFeedback(
                () -> Text.literal("Sound test " + (opening ? "OPEN" : "CLOSE")
                        + " para '" + record.id() + "' desde "
                        + origin.getX() + " " + origin.getY() + " " + origin.getZ()
                        + " | radio fijo: 64 bloques."),
                false
        );
        return 1;
    }

    private static int info(CommandContext<ServerCommandSource> ctx) {
        DoorRecord record = DoorManager.get(ctx.getSource().getServer(), id(ctx));
        if (record == null) return error(ctx, "No existe esa puerta.");

        String message = "ID=" + record.id()
                + " | " + record.dimension()
                + " | ANCLA=" + record.masterPos().getX() + " " + record.masterPos().getY() + " " + record.masterPos().getZ()
                + " | facing=" + record.facing().asString()
                + " | state=" + record.state()
                + " | locked=" + record.locked()
                + " | size=" + record.width() + "x" + record.height() + "x" + record.depth()
                + " | volume=" + record.volume();

        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

    private static int list(CommandContext<ServerCommandSource> ctx) {
        var all = DoorManager.all(ctx.getSource().getServer());
        if (all.isEmpty()) {
            ctx.getSource().sendFeedback(() -> Text.literal("No hay puertas registradas."), false);
            return 1;
        }

        ctx.getSource().sendFeedback(
                () -> Text.literal("Puertas (" + all.size() + "): "
                        + String.join(", ", all.stream().map(DoorRecord::id).toList())),
                false
        );
        return all.size();
    }

    private static int teleport(CommandContext<ServerCommandSource> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        DoorRecord record = DoorManager.get(ctx.getSource().getServer(), id(ctx));
        if (record == null) return error(ctx, "No existe esa puerta.");

        ServerWorld world = DoorManager.resolveWorld(ctx.getSource().getServer(), record);
        if (world == null) return error(ctx, "Dimensión no disponible.");

        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
        BlockPos p = record.masterPos();
        player.teleport(world, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5,
                player.getYaw(), player.getPitch());
        return 1;
    }

    private static int center(CommandContext<ServerCommandSource> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        DoorRecord record = DoorManager.get(ctx.getSource().getServer(), id(ctx));
        if (record == null) return error(ctx, "No existe esa puerta.");

        DoorNetworking.send(
                ctx.getSource().getPlayerOrThrow(),
                PreviewPayload.fixed(
                        record.id(),
                        record.masterPos(),
                        record.facing(),
                        record.width(),
                        record.height(),
                        record.depth())
        );

        BlockPos p = record.masterPos();
        ctx.getSource().sendFeedback(
                () -> Text.literal("Ancla/master de '" + record.id() + "': "
                        + p.getX() + " " + p.getY() + " " + p.getZ()
                        + " | " + record.width() + "x" + record.height() + "x" + record.depth()
                        + ". Preview visual activado."),
                false
        );
        return 1;
    }

    private static int previewDoor(CommandContext<ServerCommandSource> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        DoorRecord record = DoorManager.get(ctx.getSource().getServer(), id(ctx));
        if (record == null) return error(ctx, "No existe esa puerta.");

        DoorNetworking.send(
                ctx.getSource().getPlayerOrThrow(),
                PreviewPayload.fixed(
                        record.id(),
                        record.masterPos(),
                        record.facing(),
                        record.width(),
                        record.height(),
                        record.depth())
        );

        ctx.getSource().sendFeedback(
                () -> Text.literal("Preview activo para '" + record.id()
                        + "'. Usa /puerta preview off para ocultarlo."),
                false
        );
        return 1;
    }

    private static int previewOff(CommandContext<ServerCommandSource> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        DoorNetworking.send(ctx.getSource().getPlayerOrThrow(), PreviewPayload.off());
        return 1;
    }

    private static int groupCreate(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.createGroup(ctx.getSource().getServer(), group(ctx)));
    }

    private static int groupDelete(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.deleteGroup(ctx.getSource().getServer(), group(ctx)));
    }

    private static int groupAdd(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.addToGroup(ctx.getSource().getServer(), group(ctx), id(ctx)));
    }

    private static int groupRemove(CommandContext<ServerCommandSource> ctx) {
        return reply(ctx, DoorManager.removeFromGroup(ctx.getSource().getServer(), group(ctx), id(ctx)));
    }

    private static int groupSet(CommandContext<ServerCommandSource> ctx, boolean open) {
        return reply(ctx, DoorManager.setGroupOpen(ctx.getSource().getServer(), group(ctx), open));
    }

    private static int groupInfo(CommandContext<ServerCommandSource> ctx) {
        String group = group(ctx);
        Set<String> members = DoorManager.state(ctx.getSource().getServer()).groups().get(group);
        if (members == null) return error(ctx, "No existe ese grupo.");

        ctx.getSource().sendFeedback(
                () -> Text.literal("Grupo '" + group + "' (" + members.size() + "): "
                        + String.join(", ", members)),
                false
        );
        return 1;
    }

    private static int groupList(CommandContext<ServerCommandSource> ctx) {
        Set<String> groups = DoorManager.state(ctx.getSource().getServer()).groups().keySet();
        ctx.getSource().sendFeedback(
                () -> Text.literal(groups.isEmpty()
                        ? "No hay grupos."
                        : "Grupos: " + String.join(", ", groups)),
                false
        );
        return groups.size();
    }

    private static String id(CommandContext<ServerCommandSource> ctx) {
        return normalizeIdentifier(IdentifierArgumentType.getIdentifier(ctx, "id"));
    }

    private static String group(CommandContext<ServerCommandSource> ctx) {
        return normalizeIdentifier(IdentifierArgumentType.getIdentifier(ctx, "group"));
    }

    private static String normalizeIdentifier(Identifier identifier) {
        return "minecraft".equals(identifier.getNamespace())
                ? identifier.getPath()
                : identifier.toString();
    }

    private static int reply(CommandContext<ServerCommandSource> ctx, DoorManager.OperationResult result) {
        if (!result.success()) return error(ctx, result.message());
        ctx.getSource().sendFeedback(() -> Text.literal(result.message()), false);
        return 1;
    }

    private static int error(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendError(Text.literal(message));
        return 0;
    }

    private static CompletableFuture<Suggestions> suggestDoorIds(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        DoorManager.state(ctx.getSource().getServer()).doors().keySet().forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestGroups(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        DoorManager.state(ctx.getSource().getServer()).groups().keySet().forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestDirections(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        builder.suggest("north").suggest("south").suggest("east").suggest("west");
        return builder.buildFuture();
    }
}
