package dev.jupiter;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.ToolMaterials;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.block.Block;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import org.joml.Vector3f;

final class OAlgoBlade extends SwordItem {
    private static final ToolMaterial MATERIAL = new BladeMaterial();
    private static final DustParticleEffect SPARK = new DustParticleEffect(new Vector3f(1, 0.71F, 0.18F), 0.95F);
    private static final int EFFECT_TICKS = 40;
    private static final int COOLDOWN_TICKS = 100;

    OAlgoBlade() {
        super(MATERIAL, new Item.Settings().attributeModifiers(SwordItem.createAttributeModifiers(MATERIAL, 3, -2.4F)));
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayerEntity player && target.getWorld() instanceof ServerWorld world) {
            world.spawnParticles(SPARK, target.getX(), target.getBodyY(0.55), target.getZ(),
                    14, target.getWidth() * 0.32, target.getHeight() * 0.25, target.getWidth() * 0.32, 0.03);
            if (target.isAlive() && !player.getItemCooldownManager().isCoolingDown(this)
                    && !target.hasStatusEffect(Jupiter.BUOYANCY)
                    && target.addStatusEffect(new StatusEffectInstance(Jupiter.BUOYANCY, EFFECT_TICKS, 0, false, false, true), player)) {
                player.getItemCooldownManager().set(this, COOLDOWN_TICKS);
                world.playSound(null, target.getBlockPos(), Jupiter.BLADE_LIFT, SoundCategory.PLAYERS, 0.75F, 1.15F);
            }
        }
        return super.postHit(stack, target, attacker);
    }

    private static final class BladeMaterial implements ToolMaterial {
        @Override public int getDurability() { return 2031; }
        @Override public float getMiningSpeedMultiplier() { return ToolMaterials.DIAMOND.getMiningSpeedMultiplier(); }
        @Override public float getAttackDamage() { return 6; }
        @Override public TagKey<Block> getInverseTag() { return ToolMaterials.DIAMOND.getInverseTag(); }
        @Override public int getEnchantability() { return ToolMaterials.DIAMOND.getEnchantability(); }
        @Override public Ingredient getRepairIngredient() { return Ingredient.ofItems(Jupiter.KEY_FRAGMENT); }
    }
}
