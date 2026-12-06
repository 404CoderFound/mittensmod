package dev.mittens.client;

import dev.mittens.entity.MittensEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

public final class KittenModel extends EntityModel<MittensEntity> {
    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart leftPaw;
    private final ModelPart rightPaw;
    private final ModelPart leftHind;
    private final ModelPart rightHind;

    public KittenModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        tail = root.getChild("tail");
        leftPaw = root.getChild("left_paw");
        rightPaw = root.getChild("right_paw");
        leftHind = root.getChild("left_hind");
        rightHind = root.getChild("right_hind");
    }

    public static TexturedModelData geometry() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        ModelPartData head = root.addChild("head",
                ModelPartBuilder.create().uv(0, 0).cuboid(-6, -8, -4, 12, 9, 8),
                ModelTransform.pivot(0, 14, -2));
        head.addChild("left_ear", ModelPartBuilder.create().uv(0, 19).cuboid(-2, -5, -1, 4, 5, 2),
                ModelTransform.of(-4.3f, -7, -1.6f, 0, 0, -0.22f));
        head.addChild("right_ear", ModelPartBuilder.create().uv(0, 19).cuboid(-2, -5, -1, 4, 5, 2),
                ModelTransform.of(4.3f, -7, -1.6f, 0, 0, 0.22f));
        root.addChild("body", ModelPartBuilder.create().uv(0, 29).cuboid(-4, -5, -4, 8, 8, 10),
                ModelTransform.pivot(0, 20, 1));
        for (int side : new int[]{-1, 1}) {
            String name = side < 0 ? "left" : "right";
            root.addChild(name + "_paw", ModelPartBuilder.create().uv(40, 0).cuboid(-1.5f, 0, -1.75f, 3, 5, 4),
                    ModelTransform.pivot(side * 2.45f, 19, -2.3f));
            root.addChild(name + "_hind", ModelPartBuilder.create().uv(40, 11).cuboid(-2, 0, -2, 4, 4, 5),
                    ModelTransform.pivot(side * 3.2f, 20, 3));
        }
        root.addChild("tail", ModelPartBuilder.create().uv(40, 23).cuboid(-1, -1, 0, 2, 2, 8),
                ModelTransform.of(0, 21, 6, 0.17f, 0.3f, 0));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void setAngles(MittensEntity entity, float limbAngle, float limbDistance, float age,
                          float headYaw, float headPitch) {
        head.yaw = MathHelper.clamp(headYaw * MathHelper.RADIANS_PER_DEGREE, -0.82f, 0.82f);
        head.pitch = MathHelper.clamp(headPitch * MathHelper.RADIANS_PER_DEGREE, -0.45f, 0.53f);
        head.roll = MathHelper.sin(age * 0.055f) * 0.065f;
        tail.yaw = 0.35f + MathHelper.sin(age * 0.105f) * 0.19f;
        float stride = MathHelper.cos(limbAngle * 0.72f) * Math.min(limbDistance, 1.0f) * 0.55f;
        leftPaw.pitch = stride;
        rightPaw.pitch = -stride;
        leftHind.pitch = -stride;
        rightHind.pitch = stride;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(matrices, vertices, light, overlay, color);
    }
}
