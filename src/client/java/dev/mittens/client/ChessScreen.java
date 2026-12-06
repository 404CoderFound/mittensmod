package dev.mittens.client;

import dev.mittens.Mittens;
import dev.mittens.network.ChessPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;

public final class ChessScreen extends Screen {
    private static final Identifier PORTRAIT = Mittens.id("textures/gui/portrait.png");
    private static final Identifier BLINK = Mittens.id("textures/gui/portrait_blink.png");
    private static final Identifier PIECES = Mittens.id("textures/gui/pieces.png");
    private static final String TYPES = "pnbrqk";
    private static final String FILES = "abcdefgh";
    private static final int CREAM = 0xfff1debb;
    private static final int MUTED = 0xffbbaa90;
    private static final int ACCENT = 0xffe6b781;
    private static final int PANEL = 0xff251d1a;
    private static final int EDGE = 0xff644939;
    private static final int LIGHT = 0xffdcc49d;
    private static final int DARK = 0xff805743;

    private ChessPackets.State state;
    private final char[] board = new char[64];
    private List<String> legal = List.of();
    private ButtonWidget resignButton;
    private ButtonWidget drawButton;
    private int tile;
    private int left;
    private int top;
    private int aside;
    private int selection = -1;
    private int cursor;
    private boolean keyboardCursor;
    private boolean resignPrompt;
    private String promotion = "";
    private int ticks;

    public ChessScreen(ChessPackets.State initial) {
        super(Text.literal("Chess with Mittens"));
        setState(initial);
    }

    public boolean accept(ChessPackets.State update) {
        if (!state.session().equals(update.session())) {
            return false;
        }
        if (update.revision() >= state.revision()) {
            setState(update);
        }
        return true;
    }

    private void setState(ChessPackets.State update) {
        state = update;
        legal = update.legal().isEmpty() ? List.of() : List.of(update.legal().split(" "));
        Arrays.fill(board, ' ');
        int square = 0;
        for (char token : update.fen().split(" ", 2)[0].toCharArray()) {
            if (token >= '1' && token <= '8') {
                square += token - '0';
            } else if (token != '/' && square < board.length) {
                board[square++] = token;
            }
        }
        selection = -1;
        promotion = "";
        resignPrompt = false;
        updateButtons();
    }

    @Override
    protected void init() {
        tile = Math.clamp(Math.min((width - 145) / 8, (height - 46) / 8), 11, 28);
        left = (width - (tile * 8 + 126)) / 2;
        top = (height - tile * 8) / 2;
        aside = left + tile * 8 + 12;
        int buttonY = top + tile * 8 - 19;
        resignButton = addDrawableChild(ButtonWidget.builder(Text.literal("Resign"), button -> {
            if (resignPrompt) {
                send("resign");
            } else {
                resignPrompt = true;
                updateButtons();
            }
        }).dimensions(aside, buttonY, 65, 18).build());
        drawButton = addDrawableChild(ButtonWidget.builder(Text.literal("Draw"), button -> send("draw"))
                .dimensions(aside + 67, buttonY, 45, 18).build());
        updateButtons();
    }

    private void updateButtons() {
        if (resignButton != null) {
            resignButton.active = !state.finished();
            resignButton.setMessage(Text.literal(resignPrompt ? "Confirm" : "Resign"));
            drawButton.active = state.claimable();
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // The chess screen draws its own backdrop before the board and controls.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fillGradient(0, 0, width, height, 0xf0181716, 0xf0100d0e);
        context.fill(left - 17, top - 24, aside + 121, top + tile * 8 + 19, PANEL);
        context.drawBorder(left - 17, top - 24, aside - left + 138, tile * 8 + 43, EDGE);
        String caption = state.finale() ? "THE FINAL BOARD" : "CHESS WITH MITTENS";
        context.drawText(textRenderer, caption, left, top - 15, ACCENT, false);
        String side = "WHITE / YOU";
        context.drawText(textRenderer, side, aside + 112 - textRenderer.getWidth(side), top - 15, MUTED, false);
        renderBoard(context);
        renderOpponent(context);
        if (!promotion.isEmpty()) {
            renderPromotion(context);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderBoard(DrawContext context) {
        String lastMove = state.lastMove();
        boolean whiteTurn = state.fen().contains(" w ");
        for (int square = 0; square < 64; square++) {
            int row = square / 8;
            int column = square % 8;
            int x = left + column * tile;
            int y = top + row * tile;
            String name = notation(square);
            int color = (row + column) % 2 == 0 ? LIGHT : DARK;
            if (lastMove.startsWith(name) || lastMove.length() >= 4 && lastMove.substring(2, 4).equals(name)) {
                color = (row + column) % 2 == 0 ? 0xffbcb477 : 0xff857743;
            }
            if (selection == square) {
                color = 0xffad9454;
            }
            char piece = board[square];
            if (state.check() && piece == (whiteTurn ? 'K' : 'k')) {
                color = 0xffb8574d;
            }
            context.fill(x, y, x + tile, y + tile, color);
            renderPiece(context, piece, x, y, tile);
            if (selection >= 0 && hasDestination(notation(selection) + name)) {
                int centerX = x + tile / 2;
                int centerY = y + tile / 2;
                if (piece == ' ') {
                    context.fill(centerX - 2, centerY - 2, centerX + 3, centerY + 3, 0xff385746);
                } else {
                    context.drawBorder(x + 1, y + 1, tile - 2, tile - 2, 0xff385746);
                }
            }
            if (keyboardCursor && cursor == square) {
                context.drawBorder(x, y, tile, tile, 0xfffdf7db);
            }
        }
        for (int index = 0; index < 8; index++) {
            context.drawText(textRenderer, String.valueOf(FILES.charAt(index)), left + index * tile + tile / 2 - 2,
                    top + tile * 8 + 5, MUTED, false);
            context.drawText(textRenderer, Integer.toString(8 - index), left - 11,
                    top + index * tile + tile / 2 - 3, MUTED, false);
        }
    }

    private void renderOpponent(DrawContext context) {
        int sideHeight = tile * 8;
        int portraitSize = Math.min(60, Math.max(32, sideHeight - 80));
        int portraitX = aside + (112 - portraitSize) / 2;
        context.drawTexture(ticks % 127 >= 124 ? BLINK : PORTRAIT, portraitX, top, portraitSize, portraitSize,
                0.0f, 0.0f, 64, 64, 64, 64);
        int y = top + portraitSize + 5;
        context.drawCenteredTextWithShadow(textRenderer, "MITTENS", aside + 56, y, CREAM);
        y += 14;
        context.drawTextWrapped(textRenderer, Text.literal(state.status()), aside, y, 112, ACCENT);
        y += 23;
        if (!state.history().isEmpty() && top + sideHeight - 21 - y >= 9) {
            context.enableScissor(aside, y, aside + 112, top + sideHeight - 22);
            context.drawTextWrapped(textRenderer, Text.literal(state.history()), aside, y, 112, MUTED);
            context.disableScissor();
        }
    }

    private void renderPromotion(DrawContext context) {
        int x = left + tile * 4 - 48;
        int y = top + tile * 4 - 20;
        context.fill(x - 4, y - 4, x + 100, y + 36, PANEL);
        context.drawBorder(x - 4, y - 4, 104, 40, ACCENT);
        context.drawCenteredTextWithShadow(textRenderer, "PROMOTE PAWN", x + 48, y, CREAM);
        for (int index = 0; index < 4; index++) {
            int pieceX = x + index * 24;
            context.fill(pieceX, y + 11, pieceX + 23, y + 34, DARK);
            renderPiece(context, "QRBN".charAt(index), pieceX, y + 11, 23);
        }
    }

    private static void renderPiece(DrawContext context, char piece, int x, int y, int size) {
        int type = TYPES.indexOf(Character.toLowerCase(piece));
        if (type >= 0) {
            context.drawTexture(PIECES, x, y, size, size, (float) (16 * type),
                    Character.isUpperCase(piece) ? 0.0f : 16.0f, 16, 16, 96, 32);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) {
            return super.mouseClicked(x, y, button);
        }
        keyboardCursor = false;
        if (!promotion.isEmpty()) {
            int index = (int) Math.floor((x - (left + tile * 4 - 48)) / 24);
            int topChoice = top + tile * 4 - 9;
            if (index >= 0 && index < 4 && y >= topChoice && y < topChoice + 23) {
                promote("qrbn".charAt(index));
            }
            return true;
        }
        if (x >= left && x < left + tile * 8 && y >= top && y < top + tile * 8) {
            cursor = (int) ((y - top) / tile) * 8 + (int) ((x - left) / tile);
            choose(cursor);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!promotion.isEmpty()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                promotion = "";
            } else if (key == GLFW.GLFW_KEY_Q || key == GLFW.GLFW_KEY_R
                    || key == GLFW.GLFW_KEY_B || key == GLFW.GLFW_KEY_N) {
                promote(Character.toLowerCase((char) key));
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && resignPrompt) {
            resignPrompt = false;
            updateButtons();
            return true;
        }
        int column = cursor % 8;
        int row = cursor / 8;
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> cursor -= column > 0 ? 1 : 0;
            case GLFW.GLFW_KEY_RIGHT -> cursor += column < 7 ? 1 : 0;
            case GLFW.GLFW_KEY_UP -> cursor -= row > 0 ? 8 : 0;
            case GLFW.GLFW_KEY_DOWN -> cursor += row < 7 ? 8 : 0;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (!keyboardCursor || getFocused() != null) {
                    return super.keyPressed(key, scanCode, modifiers);
                }
                choose(cursor);
            }
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        keyboardCursor = true;
        setFocused(null);
        return true;
    }

    private void choose(int square) {
        String target = notation(square);
        if (selection >= 0) {
            String move = notation(selection) + target;
            if (legal.contains(move)) {
                sendMove(move);
                return;
            }
            if (hasDestination(move)) {
                promotion = move;
                return;
            }
        }
        selection = hasDestination(target) ? square : -1;
    }

    private void promote(char piece) {
        String move = promotion + piece;
        if (legal.contains(move)) {
            sendMove(move);
        }
    }

    private void sendMove(String move) {
        send(hasShiftDown() ? "draw:" + move : move);
    }

    private void send(String action) {
        selection = -1;
        promotion = "";
        resignPrompt = false;
        updateButtons();
        ClientPlayNetworking.send(new ChessPackets.Action(state.session(), state.revision(), action));
    }

    private boolean hasDestination(String prefix) {
        return legal.stream().anyMatch(move -> move.startsWith(prefix));
    }

    private static String notation(int square) {
        return "" + FILES.charAt(square % 8) + (8 - square / 8);
    }
}
