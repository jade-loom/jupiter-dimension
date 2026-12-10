package dev.jupiter.client;

import dev.jupiter.Jupiter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.entity.model.EntityModelLayer;

public final class JupiterClient implements ClientModInitializer {
    static final EntityModelLayer FLYING_KEY = new EntityModelLayer(Jupiter.id("flying_key"), "main");

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(FLYING_KEY, FlyingKeyModel::textureData);
        EntityRendererRegistry.register(Jupiter.FLYING_KEY, FlyingKeyRenderer::new);
        JupiterPlanet.register();
        HandledScreens.register(Jupiter.ATLAS_HANDLER, JupiterAtlasScreen::new);
    }
}
