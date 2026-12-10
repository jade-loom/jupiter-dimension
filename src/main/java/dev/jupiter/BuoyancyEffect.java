package dev.jupiter;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

final class BuoyancyEffect extends StatusEffect {
    BuoyancyEffect() {
        super(StatusEffectCategory.HARMFUL, 0xFFD065);
    }
}
