package dev.mittens.story;

import dev.mittens.Mittens;
import dev.mittens.network.ChessPackets;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

public final class MittensGameTests implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void kittenSpawnsAndTableRecipeLoads(TestContext context) {
        context.setBlockState(0, 0, 0, Blocks.OAK_PLANKS);
        var kitten = context.spawnEntity(Mittens.ENTITY, 0, 1, 0);
        context.assertTrue(kitten.isAlive() && kitten.getMaxHealth() == 8,
                "The registered entity should spawn with Mittens' attributes");
        context.assertTrue(context.getWorld().getRecipeManager().get(Mittens.id("chess_table")).isPresent(),
                "The chess table recipe should load");
        context.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void journalRestoresVisitCountsAndTrust(TestContext context) {
        var player = context.createMockCreativeServerPlayerInWorld();
        var journal = PlayerJournal.get(player);
        var memory = journal.memory(player);
        var familiar = new BlockPos(10, 64, 10);
        var away = familiar.add(20, 0, 0);
        String dimension = "minecraft:overworld";
        for (int visit = 0; visit < 3; visit++) {
            memory.observe(dimension, familiar);
            memory.observe(dimension, away);
        }
        memory.trust = 2;
        memory.advance();
        var registries = context.getWorld().getRegistryManager();
        var nbt = journal.writeNbt(new NbtCompound(), registries);
        var loaded = PlayerJournal.read(nbt, registries).memory(player);
        context.assertTrue(nbt.getInt("version") == 1 && loaded.trust == 2 && loaded.phase == 3,
                "The journal should preserve schema version, trust and phase");
        context.assertTrue(familiar.equals(loaded.familiarSite(dimension, away)),
                "Repeated visits should survive the save and load");
        context.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void chessPacketsPreserveSessionAndBoard(TestContext context) {
        var action = new ChessPackets.Action(UUID.randomUUID(), 12, "e2e4");
        var state = new ChessPackets.State(action.session(), 12,
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "", "e2e4 e2e3", "", "Your move.", false, false, false, true, true);
        var buffer = new RegistryByteBuf(Unpooled.buffer(), context.getWorld().getRegistryManager());
        try {
            ChessPackets.Action.CODEC.encode(buffer, action);
            ChessPackets.State.CODEC.encode(buffer, state);
            context.assertTrue(action.equals(ChessPackets.Action.CODEC.decode(buffer)),
                    "Action packet should preserve revision and move");
            context.assertTrue(state.equals(ChessPackets.State.CODEC.decode(buffer)),
                    "State packet should preserve full board and UI state");
        } finally {
            buffer.release();
        }
        context.complete();
    }
}
