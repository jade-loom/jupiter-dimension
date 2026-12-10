package dev.jupiter.client;

import dev.jupiter.entity.FlyingKey;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

final class FlyingKeyModel extends SinglePartEntityModel<FlyingKey> {
    private final ModelPart root;
    private final ModelPart key;
    private final ModelPart leftWing;
    private final ModelPart rightWing;

    FlyingKeyModel(ModelPart root) {
        this.root = root;
        key = root.getChild("key");
        leftWing = key.getChild("left_wing");
        rightWing = key.getChild("right_wing");
    }

    static TexturedModelData textureData() {
        ModelData data = new ModelData();
        ModelPartData key = data.getRoot().addChild("key", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2, -8, -1.5F, 4, 2, 3)
                .uv(14, 0).cuboid(-3, -6, -1.5F, 2, 4, 3)
                .uv(24, 0).cuboid(1, -6, -1.5F, 2, 4, 3)
                .uv(34, 0).cuboid(-2, -2, -1.5F, 4, 2, 3)
                .uv(0, 10).cuboid(-1, 0, -1, 2, 8, 2)
                .uv(10, 10).cuboid(1, 4, -1, 2, 2, 2)
                .uv(19, 10).cuboid(1, 7, -1, 3, 1, 2)
                .uv(31, 10).cuboid(-1.5F, 0, -1, 3, 1, 2, new Dilation(0.1F)),
                ModelTransform.pivot(0, 16, 0));
        key.addChild("left_wing", ModelPartBuilder.create()
                .uv(0, 25).cuboid(0, -1, 0, 6, 2, 4)
                .uv(0, 32).cuboid(1, 0, 3, 5, 1, 3)
                .uv(0, 37).cuboid(2, 0, 6, 3, 1, 2),
                ModelTransform.pivot(2.5F, -3, 0.5F));
        key.addChild("right_wing", ModelPartBuilder.create()
                .uv(0, 25).mirrored().cuboid(-6, -1, 0, 6, 2, 4)
                .uv(0, 32).cuboid(-6, 0, 3, 5, 1, 3)
                .uv(0, 37).cuboid(-5, 0, 6, 3, 1, 2),
                ModelTransform.pivot(-2.5F, -3, 0.5F));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void setAngles(FlyingKey entity, float limbAngle, float limbDistance, float age,
                          float headYaw, float headPitch) {
        byte phase = entity.flightPhase();
        float bob = MathHelper.sin(age * 0.19F);
        key.pivotY = 16 + bob * (phase == FlyingKey.HOVERING ? 0.8F : 0.28F);
        key.roll = phase == FlyingKey.HOVERING ? MathHelper.sin(age * 0.12F) * 0.12F : 0;
        key.pitch = switch (phase) {
            case FlyingKey.WINDUP -> -0.5F;
            case FlyingKey.CHARGING -> 1.02F;
            default -> 0.08F + bob * 0.05F;
        };
        float speed = phase == FlyingKey.HOVERING ? 1.25F : 2.45F;
        float flap = MathHelper.sin(age * speed) * (phase == FlyingKey.CHARGING ? 0.32F : 0.65F);
        leftWing.roll = flap - 0.16F;
        rightWing.roll = -leftWing.roll;
        leftWing.yaw = phase == FlyingKey.CHARGING ? -0.42F : -0.13F + bob * 0.06F;
        rightWing.yaw = -leftWing.yaw;
    }
}
