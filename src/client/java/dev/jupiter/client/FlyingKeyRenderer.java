package dev.jupiter.client;

import dev.jupiter.Jupiter;
import dev.jupiter.entity.FlyingKey;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

final class FlyingKeyRenderer extends MobEntityRenderer<FlyingKey, FlyingKeyModel> {
    private static final Identifier TEXTURE = Jupiter.id("textures/entity/flying_key.png");

    FlyingKeyRenderer(EntityRendererFactory.Context context) {
        super(context, new FlyingKeyModel(context.getPart(JupiterClient.FLYING_KEY)), 0.26F);
    }

    @Override
    public Identifier getTexture(FlyingKey entity) {
        return TEXTURE;
    }
}
