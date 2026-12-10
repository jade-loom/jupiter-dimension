package dev.jupiter.mixin;

import dev.jupiter.Jupiter;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingFallDamageMixin {
    @Inject(method = "handleFallDamage", at = @At("HEAD"), cancellable = true)
    private void jupiter$skipFallDamage(float distance, float multiplier, DamageSource source,
                                        CallbackInfoReturnable<Boolean> callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            callback.setReturnValue(false);
        }
    }
}
