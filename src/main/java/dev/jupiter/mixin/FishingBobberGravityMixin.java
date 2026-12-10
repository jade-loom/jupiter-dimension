package dev.jupiter.mixin;

import dev.jupiter.Jupiter;
import net.minecraft.entity.projectile.FishingBobberEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(FishingBobberEntity.class)
abstract class FishingBobberGravityMixin {
    @ModifyConstant(method = "tick", constant = @Constant(doubleValue = -0.03))
    private double jupiter$scaleBobberGravity(double gravity) {
        FishingBobberEntity bobber = (FishingBobberEntity) (Object) this;
        return bobber.getWorld().getRegistryKey().equals(Jupiter.WORLD) ? gravity * 0.5 : gravity;
    }
}
