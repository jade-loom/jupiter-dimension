package dev.jupiter.client;

import dev.jupiter.atlas.AtlasMap;
import dev.jupiter.atlas.AtlasScreenHandler;
import dev.jupiter.atlas.AtlasWaypoint;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;

final class JupiterAtlasScreen extends HandledScreen<AtlasScreenHandler> {
    private static final double ROTATION_PER_MS = Math.PI * 2 / 48_000;
    private static final AtlasWaypoint[] WAYPOINTS = AtlasWaypoint.values();
    private static final int LABEL = 0xFFEAC9A7;
    private AtlasProjection projection;
    private double yaw;
    private double pitch;
    private double pressX;
    private double pressY;
    private boolean pressed;
    private boolean dragged;
    private long clock;
    private long resumeAt;
    private int centerX;
    private int centerY;
    private int radius;
    private int sidebar;

    JupiterAtlasScreen(AtlasScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        BlockPos focus = handler.destinations().blackSpot().orElse(BlockPos.ORIGIN);
        yaw = AtlasMap.longitude(focus.getX());
        pitch = AtlasMap.latitude(focus.getZ());
        projection = new AtlasProjection(yaw, pitch);
    }

    @Override
    protected void init() {
        backgroundWidth = Math.min(416, width - 18);
        backgroundHeight = Math.min(268, height - 18);
        super.init();

        sidebar = x + backgroundWidth - 142;
        centerX = x + (backgroundWidth - 144) / 2;
        centerY = y + backgroundHeight / 2 + 9;
        radius = Math.max(38, Math.min(backgroundHeight - 69, backgroundWidth - 164) / 2);

        int row = y + 67;
        for (AtlasWaypoint target : WAYPOINTS) {
            var button = ButtonWidget.builder(target.title(), ignored -> travel(target.ordinal()))
                    .dimensions(sidebar + 12, row, 118, 20).build();
            button.active = handler.destinations().get(target).isPresent();
            addDrawableChild(button);
            row += 26;
        }
    }

    @Override
    protected void drawBackground(DrawContext context, float tickDelta, int mouseX, int mouseY) {
        animate(mouseX, mouseY);

        context.fill(x, y, x + backgroundWidth, y + backgroundHeight, 0xFF3B2A31);
        context.fillGradient(x + 1, y + 1, x + backgroundWidth - 1, y + backgroundHeight - 1, 0xFF251D28, 0xFF15141E);
        context.fill(x + 1, y + 34, x + backgroundWidth - 1, y + 35, 0xFF5C4244);
        context.fill(sidebar, y + 35, sidebar + 1, y + backgroundHeight - 1, 0xFF4A3439);
        context.drawText(textRenderer, title, x + 12, y + 13, 0xFFFFDEB8, false);
        context.drawText(textRenderer, Text.translatable("atlas.jupiter.waypoints"), sidebar + 12, y + 49, LABEL, false);

        drawStars(context);
        JupiterPlanet.drawGlobe(context, centerX, centerY, radius, yaw, pitch);
        context.getMatrices().push();
        context.getMatrices().translate(0, 0, 240);
        for (AtlasWaypoint target : WAYPOINTS) {
            var marker = marker(target);
            if (marker != null) drawMarker(context, marker, target, mouseX, mouseY);
        }
        context.getMatrices().pop();

        Text coordinates = Text.translatable("atlas.jupiter.controls");
        if (contains(mouseX, mouseY)) {
            var pos = mapPoint(mouseX, mouseY);
            coordinates = Text.translatable("atlas.jupiter.coordinates",
                    Math.round(pos.longitude() * AtlasMap.RANGE / Math.PI),
                    Math.round(pos.latitude() * -2 * AtlasMap.RANGE / Math.PI));
        }
        context.drawCenteredTextWithShadow(textRenderer, coordinates, centerX, y + backgroundHeight - 13, LABEL);
        context.drawText(textRenderer, Text.translatable("atlas.jupiter.credit"), sidebar + 12,
                y + backgroundHeight - 13, 0xFFA49198, false);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        AtlasWaypoint target = hoveredWaypoint(mouseX, mouseY);
        if (!pressed && target != null) {
            context.drawTooltip(textRenderer, target.title(), mouseX, mouseY);
        }
    }

    private void drawStars(DrawContext context) {
        int panelWidth = sidebar - x - 12;
        int panelHeight = backgroundHeight - 56;
        for (int i = 0; i < 38; i++) {
            int starX = x + 6 + (i * 193 + i * i * 7) % panelWidth;
            int starY = y + 39 + (i * 151 + i * i * 13) % panelHeight;
            context.fill(starX, starY, starX + 1, starY + 1, i % 7 == 0 ? 0xFF947679 : 0xFF463844);
        }
    }

    private void animate(int mouseX, int mouseY) {
        long now = Util.getMeasuringTimeMs();
        if (clock == 0) resumeAt = now + 2000;
        boolean spinning = !pressed && now >= resumeAt && hoveredWaypoint(mouseX, mouseY) == null;
        if (spinning) {
            yaw += Math.min(60, now - clock) * ROTATION_PER_MS;
        }
        clock = now;
        projection = new AtlasProjection(yaw, pitch);
    }

    private AtlasProjection.Point marker(AtlasWaypoint target) {
        BlockPos point = handler.destinations().get(target).orElse(null);
        if (point == null) return null;
        var local = projection.project(AtlasMap.longitude(point.getX()), AtlasMap.latitude(point.getZ()));
        if (local.depth() < 0.09) return null;
        return new AtlasProjection.Point(centerX + local.x() * radius, centerY - local.y() * radius, local.depth());
    }

    private static void drawMarker(DrawContext context, AtlasProjection.Point point, AtlasWaypoint target,
                                   int mouseX, int mouseY) {
        int px = (int) Math.round(point.x());
        int py = (int) Math.round(point.y());
        int accent = Math.hypot(mouseX - px, mouseY - py) < 7 ? 0xFFFFE6B5 : 0xFFC9A076;
        context.fill(px - 6, py - 3, px + 7, py + 4, accent);
        context.fill(px - 4, py - 4, px + 5, py + 5, accent);
        context.fill(px - 5, py - 2, px + 6, py + 3, target.color());
        context.fill(px - 3, py - 3, px + 4, py + 4, target.color());
    }

    private AtlasWaypoint hoveredWaypoint(double mouseX, double mouseY) {
        AtlasWaypoint nearest = null;
        double distance = 7;
        for (AtlasWaypoint target : WAYPOINTS) {
            var point = marker(target);
            if (point == null) continue;
            double offset = Math.hypot(mouseX - point.x(), mouseY - point.y());
            if (offset < distance) {
                nearest = target;
                distance = offset;
            }
        }
        return nearest;
    }

    private boolean contains(double mouseX, double mouseY) {
        return Math.hypot(mouseX - centerX, mouseY - centerY) < radius;
    }

    private AtlasProjection.Coordinates mapPoint(double mouseX, double mouseY) {
        double x = (mouseX - centerX) / radius;
        double y = (centerY - mouseY) / radius;
        return projection.unproject(x, y, Math.sqrt(Math.max(0, 1 - x * x - y * y)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && contains(mouseX, mouseY)) {
            pressed = true;
            dragged = false;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (button == 0 && pressed) {
            if (dragged || Math.hypot(mouseX - pressX, mouseY - pressY) > 4) {
                yaw -= (dragged ? dx : mouseX - pressX) / radius;
                pitch = Math.clamp(pitch + (dragged ? dy : mouseY - pressY) / radius, -1.55, 1.55);
                dragged = true;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && pressed) {
            pressed = false;
            resumeAt = Util.getMeasuringTimeMs() + 1800;
            if (!dragged && Math.hypot(mouseX - pressX, mouseY - pressY) <= 4 && contains(mouseX, mouseY)) {
                AtlasWaypoint target = hoveredWaypoint(mouseX, mouseY);
                if (target != null) {
                    travel(target.ordinal());
                } else {
                    var coordinates = mapPoint(mouseX, mouseY);
                    travel(AtlasMap.surfaceButton(coordinates.longitude(), coordinates.latitude()));
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void travel(int destination) {
        if (client.interactionManager != null) {
            client.interactionManager.clickButton(handler.syncId, destination);
        }
    }

}
