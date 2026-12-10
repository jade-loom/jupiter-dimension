package dev.jupiter.client.mixin;

import dev.jupiter.Jupiter;
import dev.jupiter.client.JupiterPlanet;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
abstract class HeldAtlasMixin {
    @Shadow
    private void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                      float equipProgress, float swingProgress, Arm arm) {
        throw new AssertionError();
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void jupiter$renderFloatingAtlas(AbstractClientPlayerEntity player, float tickDelta, float pitch,
                                             Hand hand, float swingProgress, ItemStack stack, float equipProgress,
                                             MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                             CallbackInfo callback) {
        if (!stack.isOf(Jupiter.ATLAS) || player.isUsingSpyglass()) {
            return;
        }

        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == Arm.RIGHT ? 1 : -1;
        if (!player.isInvisible()) {
            matrices.push();
            matrices.translate(-0.06 * side, 0.02, -0.02);
            renderArmHoldingItem(matrices, consumers, light, equipProgress, swingProgress, arm);
            matrices.pop();
        }

        JupiterPlanet.renderFloatingAtlas(matrices, consumers, side, equipProgress, swingProgress);
        callback.cancel();
    }
}
