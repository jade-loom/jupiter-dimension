package dev.jupiter.mixin;

import dev.jupiter.Jupiter;
import net.minecraft.block.BlockState;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BoatEntity.class)
abstract class BoatFallDamageMixin {
    @Inject(method = "fall", at = @At("HEAD"))
    private void jupiter$preventImpactBreakage(double heightDifference, boolean onGround, BlockState state,
                                               BlockPos pos, CallbackInfo callback) {
        BoatEntity boat = (BoatEntity) (Object) this;
        if (onGround && boat.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            boat.fallDistance = 0;
        }
    }
}
