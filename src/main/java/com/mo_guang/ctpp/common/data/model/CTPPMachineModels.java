package com.mo_guang.ctpp.common.data.model;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.registry.registrate.MachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.provider.GTBlockstateProvider;
import com.gregtechceu.gtceu.client.model.machine.overlays.WorkableOverlays;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.ConfiguredModel;
import net.minecraftforge.client.model.generators.ModelFile;

import com.mo_guang.ctpp.CTPP;

import java.util.Locale;

import static com.gregtechceu.gtceu.common.data.models.GTMachineModels.*;

public class CTPPMachineModels {

    public static final String[] ARM_PARTS = { "base", "lower_body", "upper_body", "claw_base",
            "lower_claw_grip", "upper_claw_grip" };

    public static void electricArm(Block block, GTBlockstateProvider prov, String voltage) {
        String root = "block/electric_arm/";
        String path = root + voltage + "/";
        var paint = CTPP.id(root + "arm_" + voltage);
        var particle = GTCEu.id("block/casings/voltage/" + voltage + "/bottom");
        var body = prov.models().withExistingParent(path + "block", CTPP.id(root + "stator"))
                .texture("tier", paint).texture("particle", particle);
        prov.getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder().modelFile(body)
                .rotationX(state.getValue(RotationState.Y_AXIS.property) == Direction.DOWN ? 180 : 0).build());
        prov.models().withExistingParent(path + "item", CTPP.id(root + "item"))
                .texture("tier", paint).texture("particle", particle);
        for (String part : ARM_PARTS) {
            prov.models().withExistingParent(path + part, CTPP.id(root + "arm_parts/" + part))
                    .texture("tier", paint).texture("particle", particle);
        }
    }

    public static MachineBuilder.ModelInitializer createWorkableTieredCustomMachineModel(ResourceLocation baseModel,
                                                                                         ResourceLocation overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov.getExistingFileHelper());
            ModelFile parentModel = prov.models().getExistingFile(baseModel);

            final String tierName = GTValues.VN[builder.getOwner().getTier()].toLowerCase(Locale.ROOT);
            builder.forAllStates(state -> {
                BlockModelBuilder model = prov.models().nested().parent(parentModel);
                RecipeLogic.Status status = state.getValue(RecipeLogic.STATUS_PROPERTY);

                casingTextures(model, GTCEu.id("block/casings/voltage/" + tierName));
                return addWorkableOverlays(overlays, status, model);
            });
        };
    }

    public static MachineBuilder.ModelInitializer createMarketModel(boolean kinetic) {
        return (ctx, prov, builder) -> {
            var parent = prov.models().getExistingFile(
                    CTPP.id(kinetic ? "block/market/kinetic_market" : "block/machine/market"));
            String tier = GTValues.VN[builder.getOwner().getTier()].toLowerCase(Locale.ROOT);
            builder.forAllStatesModels(state -> {
                var model = prov.models().nested().parent(parent);
                if (!kinetic) {
                    casingTextures(model, GTCEu.id("block/casings/voltage/" + tier));
                }
                if (state.getValue(GTMachineModelProperties.IS_ACTIVE)) {
                    model.texture(kinetic ? "face" : "front",
                            CTPP.id(kinetic ? "block/market/exporter_active" : "block/market/admin_shop_active"));
                }
                return model;
            });
        };
    }

    public static MachineBuilder.ModelInitializer createTieredCustomModel(ResourceLocation baseModel) {
        return (ctx, prov, builder) -> {
            ModelFile parentModel = prov.models().getExistingFile(baseModel);

            final String tierName = GTValues.VN[builder.getOwner().getTier()].toLowerCase(Locale.ROOT);
            BlockModelBuilder model = prov.models().nested().parent(parentModel);
            casingTextures(model, GTCEu.id("block/casings/voltage/" + tierName));
            builder.forAllStatesModels(state -> model);
        };
    }
}
