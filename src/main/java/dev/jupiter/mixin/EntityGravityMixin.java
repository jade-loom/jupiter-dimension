package dev.jupiter.mixin;

import dev.jupiter.Jupiter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityGravityMixin {
    @Inject(method = "getFinalGravity", at = @At("RETURN"), cancellable = true)
    private void jupiter$adjustGravity(CallbackInfoReturnable<Double> callback) {
        Entity entity = (Entity) (Object) this;
        double gravity = callback.getReturnValueD();
        if (entity instanceof LivingEntity living && !entity.hasNoGravity() && living.hasStatusEffect(Jupiter.BUOYANCY)) {
            // Ease upward velocity toward a gentle rise instead of accelerating for all 40 ticks.
            callback.setReturnValue((entity.getVelocity().y - 0.17) * 0.22);
        } else if (entity.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            callback.setReturnValue(gravity * 0.5);
        }
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void jupiter$preventFallDamage(DamageSource source, CallbackInfoReturnable<Boolean> callback) {
        Entity entity = (Entity) (Object) this;
        if (source.isIn(DamageTypeTags.IS_FALL) && entity.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            callback.setReturnValue(true);
        }
    }
}
