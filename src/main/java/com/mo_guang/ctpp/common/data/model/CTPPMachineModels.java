package com.mo_guang.ctpp.common.data.model;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.registry.registrate.MachineBuilder;
import com.gregtechceu.gtceu.client.model.machine.overlays.WorkableOverlays;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.ModelFile;

import com.mo_guang.ctpp.CTPP;

import java.util.Locale;

import static com.gregtechceu.gtceu.common.data.models.GTMachineModels.*;

public class CTPPMachineModels {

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
