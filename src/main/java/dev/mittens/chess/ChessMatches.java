package dev.mittens.chess;

import com.github.bhlangonijr.chesslib.Board;
import dev.mittens.Mittens;
import dev.mittens.network.ChessPackets;
import dev.mittens.story.HorrorDirector;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class ChessMatches {
    private final MinecraftServer server;
    private final Map<UUID, Match> matches = new HashMap<>();
    private final ThreadPoolExecutor searches = new ThreadPoolExecutor(1, 2, 20, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), runnable -> Thread.ofPlatform().daemon().name("mittens-chess").unstarted(runnable));
    private long tick;

    public ChessMatches(MinecraftServer server) {
        this.server = server;
        searches.allowCoreThreadTimeOut(true);
    }

    public void start(ServerPlayerEntity player, int difficulty, boolean finale) {
        if (!ServerPlayNetworking.canSend(player, ChessPackets.State.ID)) {
            player.sendMessage(Text.literal("Install Mittens on your client to play chess."), false);
            return;
        }
        Match match = matches.get(player.getUuid());
        if (match == null || match.game.result() != ChessGame.Result.ACTIVE) {
            match = new Match(new ChessGame(), Math.clamp(difficulty, 0, ChessOpponent.LEVELS.size() - 1), finale, true);
            matches.put(player.getUuid(), match);
        }
        publish(player, match, true);
    }

    public boolean practice(ServerPlayerEntity player, String fen) {
        if (!ServerPlayNetworking.canSend(player, ChessPackets.State.ID)) {
            player.sendMessage(Text.literal("Install Mittens on your client to play chess."), false);
            return false;
        }
        Match current = matches.get(player.getUuid());
        if (current != null && current.game.result() == ChessGame.Result.ACTIVE) {
            player.sendMessage(Text.literal("Finish your current match before importing a position."), false);
            return false;
        }
        try {
            Match match = new Match(ChessGame.fromFen(fen), 2, false, false);
            matches.put(player.getUuid(), match);
            publish(player, match, true);
            return true;
        } catch (IllegalArgumentException invalid) {
            player.sendMessage(Text.literal(invalid.getMessage()), false);
            return false;
        }
    }

    public void handle(ServerPlayerEntity player, ChessPackets.Action packet) {
        Match match = matches.get(player.getUuid());
        if (match == null || !match.id.equals(packet.session()) || match.revision != packet.revision()
                || match.game.result() != ChessGame.Result.ACTIVE) {
            return;
        }
        if ("resign".equals(packet.action())) {
            match.game.resign();
            cancel(match);
        } else {
            if (!match.game.whiteTurn()) {
                return;
            }
            String action = packet.action();
            boolean drawAttempt = action.startsWith("draw:");
            boolean accepted = switch (action) {
                case "draw" -> match.game.claimDraw();
                default -> drawAttempt ? match.game.claimDrawAfter(action.substring(5)) : match.game.play(action);
            };
            if (!accepted) {
                publish(player, match, false);
                if (drawAttempt) {
                    player.sendMessage(Text.literal("That move does not qualify for a draw claim."), true);
                }
                return;
            }
            if (match.game.result() == ChessGame.Result.ACTIVE && !match.game.whiteTurn()) {
                match.retryAt = tick;
                queue(player.getUuid(), match);
            }
        }
        changed(player, match);
    }

    private void changed(ServerPlayerEntity player, Match match) {
        match.revision++;
        if (match.story && match.game.result() != ChessGame.Result.ACTIVE) {
            HorrorDirector.matchCompleted(player, match.game, match.finale);
        }
        publish(player, match, false);
    }

    private void queue(UUID playerId, Match match) {
        Board board = match.game.snapshot();
        try {
            match.search = searches.submit(() -> {
                String choice;
                try {
                    choice = ChessOpponent.choose(board, match.difficulty, Duration.ofMillis(380));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (RuntimeException error) {
                    Mittens.LOGGER.error("Mittens chess search failed", error);
                    choice = "";
                }
                String move = choice;
                server.execute(() -> applyReply(playerId, match, move));
            });
        } catch (RejectedExecutionException busy) {
            match.retryAt = tick + 20;
        }
    }

    private void applyReply(UUID playerId, Match match, String move) {
        if (matches.get(playerId) != match || match.game.result() != ChessGame.Result.ACTIVE
                || match.game.whiteTurn()) {
            return;
        }
        match.search = null;
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
        if (player == null) {
            remove(playerId);
            return;
        }
        if (!match.game.play(move)) {
            List<String> legal = match.game.legalMoves();
            if (legal.isEmpty() || !match.game.play(legal.getFirst())) {
                matches.remove(playerId);
                player.sendMessage(Text.literal("The match ended because Mittens could not move."), false);
                return;
            }
        }
        changed(player, match);
    }

    public void tick() {
        tick++;
        for (var entry : matches.entrySet()) {
            Match match = entry.getValue();
            if (match.search == null && tick >= match.retryAt && match.game.result() == ChessGame.Result.ACTIVE
                    && !match.game.whiteTurn()) {
                queue(entry.getKey(), match);
            }
        }
    }

    private static void publish(ServerPlayerEntity player, Match match, boolean open) {
        ChessGame game = match.game;
        boolean finished = game.result() != ChessGame.Result.ACTIVE;
        String status = finished ? game.reason() : game.whiteTurn()
                ? (game.inCheck() ? "Your move. Check." : "Your move.") : "Mittens is thinking…";
        List<String> san = game.san();
        int tailStart = Math.max(0, san.size() - 16);
        ServerPlayNetworking.send(player, new ChessPackets.State(match.id, match.revision, game.fen(),
                game.lastMove(), game.whiteTurn() ? String.join(" ", game.legalMoves()) : "",
                String.join(" ", san.subList(tailStart, san.size())),
                status, game.inCheck(), game.whiteTurn() && game.canClaimDraw(), finished, match.finale, open));
    }

    public String fen(ServerPlayerEntity player) {
        Match match = matches.get(player.getUuid());
        return match == null ? "" : match.game.fen();
    }

    public String pgn(ServerPlayerEntity player) {
        Match match = matches.get(player.getUuid());
        return match == null ? "" : match.game.pgn();
    }

    public void remove(UUID player) {
        Match match = matches.remove(player);
        if (match != null) {
            cancel(match);
        }
    }

    public void close() {
        searches.shutdownNow();
        matches.clear();
    }

    private void cancel(Match match) {
        if (match.search != null) {
            match.search.cancel(true);
            searches.purge();
            match.search = null;
        }
    }

    private static final class Match {
        private final ChessGame game;
        private final UUID id = UUID.randomUUID();
        private final int difficulty;
        private final boolean finale;
        private final boolean story;
        private int revision;
        private long retryAt;
        private Future<?> search;

        private Match(ChessGame game, int difficulty, boolean finale, boolean story) {
            this.game = game;
            this.difficulty = difficulty;
            this.finale = finale;
            this.story = story;
        }
    }
}
