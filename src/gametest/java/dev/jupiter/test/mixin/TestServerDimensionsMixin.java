package dev.jupiter.test.mixin;

import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.SaveLoading;
import net.minecraft.test.TestServer;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.dimension.DimensionOptionsRegistryHolder;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.level.LevelInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TestServer.class)
abstract class TestServerDimensionsMixin {
    // The vanilla GameTest server discards the dimension registry and uses only the flat preset.
    @Redirect(method = "method_40377", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder;toConfig(Lnet/minecraft/registry/Registry;)Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder$DimensionsConfig;"))
    private static DimensionOptionsRegistryHolder.DimensionsConfig jupiter$loadTestDimensions(
            DimensionOptionsRegistryHolder flat, Registry<DimensionOptions> ignored,
            LevelInfo info, SaveLoading.LoadContextSupplierContext context) {
        return flat.toConfig(context.dimensionsRegistryManager().get(RegistryKeys.DIMENSION));
    }

    @ModifyArg(method = "method_40377", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelProperties;<init>(Lnet/minecraft/world/level/LevelInfo;Lnet/minecraft/world/gen/GeneratorOptions;Lnet/minecraft/world/level/LevelProperties$SpecialProperty;Lcom/mojang/serialization/Lifecycle;)V"),
            index = 1)
    private static GeneratorOptions jupiter$enableTestStructures(GeneratorOptions options) {
        return options.withStructures(true);
    }
}
