package dev.jupiter.entity;

import dev.jupiter.Jupiter;
import java.util.Set;
import net.minecraft.loot.condition.LootCondition;
import net.minecraft.loot.condition.LootConditionType;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameter;
import net.minecraft.loot.context.LootContextParameters;

public enum FlockLeaderLootCondition implements LootCondition {
    INSTANCE;

    @Override
    public LootConditionType getType() {
        return Jupiter.FLOCK_LEADER_LOOT_CONDITION;
    }

    @Override
    public Set<LootContextParameter<?>> getRequiredParameters() {
        return Set.of(LootContextParameters.THIS_ENTITY);
    }

    @Override
    public boolean test(LootContext context) {
        return context.get(LootContextParameters.THIS_ENTITY) instanceof FlyingKey key && key.isFlockLeader();
    }
}
