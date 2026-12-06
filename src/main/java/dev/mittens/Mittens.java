package dev.mittens;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.mittens.chess.ChessMatches;
import dev.mittens.entity.MittensEntity;
import dev.mittens.network.ChessPackets;
import dev.mittens.story.HorrorConfig;
import dev.mittens.story.HorrorDirector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.IdentityHashMap;
import java.util.Map;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class Mittens implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("mittens");
    public static final EntityType<MittensEntity> ENTITY = Registry.register(Registries.ENTITY_TYPE, id("mittens"),
            EntityType.Builder.<MittensEntity>create(MittensEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.58f, 0.72f).disableSaving().build("mittens:mittens"));
    public static final Block TABLE = Registry.register(Registries.BLOCK, id("chess_table"),
            new ChessTableBlock(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS)));
    public static final Item PAWN = Registry.register(Registries.ITEM, id("wooden_pawn"), new Item(new Item.Settings()));
    public static final SoundEvent PIECE = sound("piece");
    public static final SoundEvent CLOCK = sound("clock");

    private static final Map<MinecraftServer, Runtime> SERVERS = new IdentityHashMap<>();
    private static HorrorConfig config;

    public static Identifier id(String path) {
        return Identifier.of("mittens", path);
    }

    private static SoundEvent sound(String path) {
        Identifier id = id(path);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static HorrorConfig config() {
        return config;
    }

    public static ChessMatches matches(MinecraftServer server) {
        return SERVERS.get(server).matches();
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, id("chess_table"), new BlockItem(TABLE, new Item.Settings()));
        FabricDefaultAttributeRegistry.register(ENTITY, MittensEntity.attributes());
        config = HorrorConfig.load();
        ChessPackets.register();

        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                SERVERS.put(server, new Runtime(new ChessMatches(server), new HorrorDirector())));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Runtime runtime = SERVERS.remove(server);
            if (runtime != null) {
                runtime.matches().close();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Runtime runtime = SERVERS.get(server);
            runtime.matches().tick();
            runtime.director().tick(server);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Runtime runtime = SERVERS.get(server);
            if (runtime != null) {
                runtime.matches().remove(handler.player.getUuid());
                runtime.director().remove(handler.player.getUuid());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ChessPackets.Action.ID, (payload, context) -> {
            Runtime runtime = SERVERS.get(context.server());
            if (runtime != null) {
                runtime.matches().handle(context.player(), payload);
            }
        });
        registerCommands();
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(literal("mittens")
                .then(literal("chess")
                        .then(literal("start")
                                .executes(context -> startChess(context.getSource().getPlayerOrThrow(), 2))
                                .then(argument("difficulty", IntegerArgumentType.integer(1, 6))
                                        .executes(context -> startChess(context.getSource().getPlayerOrThrow(),
                                                IntegerArgumentType.getInteger(context, "difficulty")))))
                        .then(literal("import").then(argument("position", StringArgumentType.greedyString())
                                .executes(context -> matches(context.getSource().getServer()).practice(
                                        context.getSource().getPlayerOrThrow(),
                                        StringArgumentType.getString(context, "position")) ? 1 : 0)))
                        .then(literal("fen").executes(context -> {
                            var player = context.getSource().getPlayerOrThrow();
                            String fen = matches(context.getSource().getServer()).fen(player);
                            player.sendMessage(Text.literal(fen.isEmpty() ? "No current match." : fen), false);
                            return 1;
                        }))
                        .then(literal("pgn").executes(context -> {
                            var player = context.getSource().getPlayerOrThrow();
                            String pgn = matches(context.getSource().getServer()).pgn(player);
                            player.sendMessage(Text.literal(pgn.isEmpty() ? "No current match." : pgn), false);
                            return 1;
                        })))
                .then(literal("status").requires(source -> source.hasPermissionLevel(2)).executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    player.sendMessage(Text.literal(HorrorDirector.status(player)), false);
                    return 1;
                }))
                .then(literal("phase").requires(source -> source.hasPermissionLevel(2))
                        .then(literal("set").then(argument("phase", IntegerArgumentType.integer(1, 6))
                                .executes(context -> {
                                    var player = context.getSource().getPlayerOrThrow();
                                    int phase = IntegerArgumentType.getInteger(context, "phase");
                                    boolean updated = HorrorDirector.setPhase(player, phase);
                                    player.sendMessage(Text.literal(updated ? "Phase set to " + phase + "."
                                            : "This story has already reached its ending."), false);
                                    return updated ? 1 : 0;
                                }))))
                .then(literal("spawn").requires(source -> source.hasPermissionLevel(2)).executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    boolean spawned = HorrorDirector.summon(player);
                    player.sendMessage(Text.literal(spawned ? "Mittens is nearby." : "No safe spot for Mittens nearby."), false);
                    return spawned ? 1 : 0;
                }))
                .then(literal("encounter").requires(source -> source.hasPermissionLevel(2)).executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    boolean staged = SERVERS.get(context.getSource().getServer()).director().trigger(player);
                    if (!staged) {
                        player.sendMessage(Text.literal("No encounter is available here."), false);
                    }
                    return staged ? 1 : 0;
                }))));
    }

    private static int startChess(ServerPlayerEntity player, int difficulty) {
        HorrorDirector.openChess(player, difficulty - 1, false);
        return 1;
    }

    private record Runtime(ChessMatches matches, HorrorDirector director) {}
}
