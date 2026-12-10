package dev.jupiter.client;

import dev.jupiter.Jupiter;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Renders the physical Atlas item and the interactive planet from the same spherical mesh. */
public final class JupiterPlanet {
    private static final VertexFormat FORMAT = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL;
    private static final Sphere DETAIL_MESH = new Sphere(48, 96);
    private static final Sphere HELD_MESH = new Sphere(24, 48);
    private static final Sphere SLOT_MESH = new Sphere(16, 32);
    private static final RenderLayer LAYER = new PlanetLayer();
    private static ShaderProgram shader;

    private JupiterPlanet() {}

    static void register() {
        CoreShaderRegistrationCallback.EVENT.register(context ->
                context.register(Jupiter.id("atlas_planet"), FORMAT, program -> shader = program));
        BuiltinItemRendererRegistry.INSTANCE.register(Jupiter.ATLAS, JupiterPlanet::renderItem);
    }

    private static void renderItem(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                                   VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        matrices.translate(0.5, 0.5, 0.5);
        matrices.scale(0.48F, 0.48F, 0.48F);
        spin(matrices, Util.getMeasuringTimeMs());
        Sphere mesh = mode == ModelTransformationMode.GUI ? SLOT_MESH : HELD_MESH;
        mesh.render(matrices.peek(), consumers.getBuffer(LAYER));
        matrices.pop();
    }

    public static void renderFloatingAtlas(MatrixStack matrices, VertexConsumerProvider consumers, int side,
                                           float equipProgress, float swingProgress) {
        long time = Util.getMeasuringTimeMs();
        double hover = Math.sin((time % 2700) * (Math.PI * 2 / 2700)) * 0.016;
        float swing = MathHelper.sin(MathHelper.sqrt(swingProgress) * MathHelper.PI);
        matrices.push();
        matrices.translate(side * (0.53 - 0.16 * swing), -0.2 - 0.58 * equipProgress + hover,
                -0.85 - 0.12 * swing);
        matrices.scale(0.113F, 0.113F, 0.113F);
        spin(matrices, time);
        HELD_MESH.render(matrices.peek(), consumers.getBuffer(LAYER));
        matrices.pop();
    }

    private static void spin(MatrixStack matrices, long time) {
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(13));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((time % 24_000) * (360F / 24_000) + 35));
    }

    static void drawGlobe(DrawContext context, int centerX, int centerY, int radius, double yaw, double pitch) {
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(centerX, centerY, 125);
        matrices.scale(radius, -radius, radius);
        // Keep the visible mesh and AtlasProjection's click coordinates in the same orientation.
        matrices.multiply(RotationAxis.POSITIVE_X.rotation((float) pitch));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float) -yaw));
        DETAIL_MESH.render(matrices.peek(), context.getVertexConsumers().getBuffer(LAYER));
        context.draw();
        matrices.pop();
    }

    private static final class PlanetLayer extends RenderLayer {
        private static final List<RenderPhase> PHASES = List.of(
                new Texture(Jupiter.id("textures/gui/cassini_jupiter.png"), true, false),
                new RenderPhase.ShaderProgram(() -> shader),
                NO_TRANSPARENCY, LEQUAL_DEPTH_TEST, ENABLE_CULLING, ALL_MASK, MAIN_TARGET, DEFAULT_TEXTURING);

        PlanetLayer() {
            super("jupiter_atlas_planet", FORMAT, VertexFormat.DrawMode.QUADS, 16_384, false, false,
                    () -> PHASES.forEach(RenderPhase::startDrawing),
                    () -> PHASES.reversed().forEach(RenderPhase::endDrawing));
        }
    }

    private record SurfacePoint(float x, float y, float z, float u, float v) {
        void emit(MatrixStack.Entry entry, VertexConsumer target) {
            target.vertex(entry, x, y, z).texture(u, v)
                    .color(255, 255, 255, 255).normal(entry, x, y, z);
        }
    }

    private static final class Sphere {
        private final SurfacePoint[][] points;

        Sphere(int latitudeSegments, int longitudeSegments) {
            points = new SurfacePoint[latitudeSegments + 1][longitudeSegments + 1];
            for (int row = 0; row <= latitudeSegments; row++) {
                float v = (float) row / latitudeSegments;
                double latitude = (0.5 - v) * Math.PI;
                double latitudeRadius = Math.cos(latitude);
                for (int column = 0; column <= longitudeSegments; column++) {
                    float u = (float) column / longitudeSegments;
                    double longitude = (u - 0.5) * 2 * Math.PI;
                    points[row][column] = new SurfacePoint((float) (latitudeRadius * Math.sin(longitude)),
                            (float) Math.sin(latitude), (float) (latitudeRadius * Math.cos(longitude)), u, v);
                }
            }
        }

        void render(MatrixStack.Entry entry, VertexConsumer target) {
            for (int row = 0; row < points.length - 1; row++) {
                SurfacePoint[] north = points[row];
                SurfacePoint[] south = points[row + 1];
                for (int column = 0; column < north.length - 1; column++) {
                    north[column].emit(entry, target);
                    south[column].emit(entry, target);
                    south[column + 1].emit(entry, target);
                    north[column + 1].emit(entry, target);
                }
            }
        }
    }
}
