package dev.mittens.client;

import dev.mittens.Mittens;
import dev.mittens.MittensClient;
import dev.mittens.entity.MittensEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public final class KittenRenderer extends MobEntityRenderer<MittensEntity, KittenModel> {
    private static final Identifier OPEN = Mittens.id("textures/entity/mittens.png");
    private static final Identifier BLINK = Mittens.id("textures/entity/mittens_blink.png");

    public KittenRenderer(EntityRendererFactory.Context context) {
        super(context, new KittenModel(context.getPart(MittensClient.KITTEN)), 0.3f);
    }

    @Override
    public Identifier getTexture(MittensEntity kitten) {
        return (kitten.age + kitten.getId() * 11) % 103 < 3 ? BLINK : OPEN;
    }
}
