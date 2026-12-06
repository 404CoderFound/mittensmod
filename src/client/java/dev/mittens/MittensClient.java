package dev.mittens;

import dev.mittens.client.ChessScreen;
import dev.mittens.client.KittenModel;
import dev.mittens.client.KittenRenderer;
import dev.mittens.network.ChessPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.model.EntityModelLayer;

public final class MittensClient implements ClientModInitializer {
    public static final EntityModelLayer KITTEN = new EntityModelLayer(Mittens.id("mittens"), "main");

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(KITTEN, KittenModel::geometry);
        EntityRendererRegistry.register(Mittens.ENTITY, KittenRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(ChessPackets.State.ID, (state, context) -> {
            var client = context.client();
            if (client.currentScreen instanceof ChessScreen screen && screen.accept(state)) {
                return;
            }
            if (state.open()) {
                client.setScreen(new ChessScreen(state));
            }
        });
    }
}
