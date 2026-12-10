package dev.jupiter;

import com.mojang.serialization.MapCodec;
import dev.jupiter.atlas.AtlasDestinations;
import dev.jupiter.atlas.AtlasScreenHandler;
import dev.jupiter.atlas.JupiterAtlasItem;
import dev.jupiter.entity.FlyingKey;
import dev.jupiter.entity.FlockLeaderLootCondition;
import dev.jupiter.world.JupiterPortal;
import dev.jupiter.world.KeySpawning;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.loot.condition.LootConditionType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Jupiter implements ModInitializer {
    public static final String ID = "jupiter";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);
    public static final RegistryKey<World> WORLD = RegistryKey.of(RegistryKeys.WORLD, id("jupiter"));
    public static final JupiterConfig CONFIG = JupiterConfig.load();

    public static final EntityType<FlyingKey> FLYING_KEY = Registry.register(
            Registries.ENTITY_TYPE, id("flying_key"),
            EntityType.Builder.create(FlyingKey::new, SpawnGroup.AMBIENT)
                    .dimensions(0.85F, 0.9F).maxTrackingRange(8).trackingTickInterval(2).build(null));
    public static final Item KEY_FRAGMENT = registerItem("key_fragment", new Item(new Item.Settings()));
    public static final LootConditionType FLOCK_LEADER_LOOT_CONDITION = Registry.register(
            Registries.LOOT_CONDITION_TYPE, id("flock_leader"),
            new LootConditionType(MapCodec.unit(FlockLeaderLootCondition.INSTANCE)));
    public static final Item O_ALGO_BLADE = registerItem("o_algo_blade", new OAlgoBlade());
    public static final Item ATLAS = registerItem("jupiter_atlas", new JupiterAtlasItem());
    public static final ScreenHandlerType<AtlasScreenHandler> ATLAS_HANDLER = Registry.register(
            Registries.SCREEN_HANDLER, id("jupiter_atlas"),
            new ExtendedScreenHandlerType<>(AtlasScreenHandler::new, AtlasDestinations.CODEC));
    public static final RegistryEntry<StatusEffect> BUOYANCY =
            Registry.registerReference(Registries.STATUS_EFFECT, id("buoyancy"), new BuoyancyEffect());

    public static final Block PORTAL = Registry.register(Registries.BLOCK, id("jupiter_portal"),
            new JupiterPortal(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE)
                    .strength(3.0F, 12.0F).nonOpaque().luminance(state -> 12)));
    public static final Item PORTAL_ITEM = registerItem("jupiter_portal",
            new BlockItem(PORTAL, new Item.Settings()));

    public static final SoundEvent PORTAL_TRAVEL = registerSound("portal_travel");
    public static final SoundEvent KEY_ALERT = registerSound("key_alert");
    public static final SoundEvent KEY_HURT = registerSound("key_hurt");
    public static final SoundEvent KEY_BREAK = registerSound("key_break");
    public static final SoundEvent BLADE_LIFT = registerSound("blade_lift");

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(FLYING_KEY, FlyingKey.attributes());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(O_ALGO_BLADE));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.add(KEY_FRAGMENT));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(ATLAS));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> entries.add(PORTAL_ITEM));

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.getRegistryKey().equals(WORLD) && player instanceof ServerPlayerEntity serverPlayer) {
                FlyingKey.alertNearby(world, Vec3d.ofCenter(pos), serverPlayer);
            }
        });
        ServerTickEvents.END_WORLD_TICK.register(KeySpawning::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                dispatcher.register(CommandManager.literal("jupiter")
                        .then(CommandManager.literal("return")
                                .requires(source -> source.getWorld().getRegistryKey().equals(WORLD))
                                .executes(context -> JupiterPortal.leave(context.getSource().getPlayerOrThrow()) ? 1 : 0))));
    }

    public static Identifier id(String path) {
        return Identifier.of(ID, path);
    }

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, id(name), item);
    }

    private static SoundEvent registerSound(String name) {
        Identifier id = id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }
}
