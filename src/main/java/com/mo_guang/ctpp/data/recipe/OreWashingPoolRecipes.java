package com.mo_guang.ctpp.data.recipe;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.world.item.ItemStack;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.config.MainConfig;
import com.mo_guang.ctpp.data.recipe.builder.create.SplashingRecipeBuilder;
import com.mo_guang.ctpp.registry.CTPPItems;
import com.mo_guang.ctpp.registry.CTPPMultiblockMachines;
import com.simibubi.create.AllBlocks;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public final class OreWashingPoolRecipes {

    private OreWashingPoolRecipes() {}

    public static void init(Consumer<FinishedRecipe> provider) {
        addControllerRecipe(provider);
        addNoByproductOreSplashingRecipes(provider);
    }

    private static void addControllerRecipe(Consumer<FinishedRecipe> provider) {
        if (MainConfig.INSTANCE == null || !MainConfig.INSTANCE.ctnhConfig.enableOreWashingPool ||
                CTPPMultiblockMachines.ORE_WASHING_POOL == null) {
            return;
        }
        VanillaRecipeHelper.addShapedRecipe(provider, CTPP.id("ore_washing_pool"),
                CTPPMultiblockMachines.ORE_WASHING_POOL.asStack(),
                "ABA",
                "CDC",
                "EFE",
                'A', AllBlocks.FLUID_TANK,
                'B', AllBlocks.MECHANICAL_MIXER,
                'C', CTPPItems.STEEL_MECHANISM,
                'D', AllBlocks.COPPER_CASING,
                'E', GTBlocks.CASING_TEMPERED_GLASS,
                'F', ChemicalHelper.get(TagPrefix.pipeNormalFluid, GTMaterials.Copper));
    }

    private static void addNoByproductOreSplashingRecipes(Consumer<FinishedRecipe> provider) {
        Set<String> seenMaterialNames = new HashSet<>();
        for (Material material : GTCEuAPI.materialManager.getRegisteredMaterials()) {
            if (material.hasFlag(MaterialFlags.DISABLE_MATERIAL_RECIPES) || !material.hasProperty(PropertyKey.ORE)) {
                continue;
            }

            String idKey = seenMaterialNames.add(material.getName()) ? material.getName() :
                    material.getModid() + "_" + material.getName();

            if (material.shouldGenerateRecipesFor(TagPrefix.crushed)) {
                ItemStack input = ChemicalHelper.get(TagPrefix.crushed, material);
                ItemStack output = GTUtil.copyFirst(
                        ChemicalHelper.get(TagPrefix.crushedPurified, material),
                        ChemicalHelper.get(TagPrefix.dust, material));
                saveSplashingRecipe(provider, "ctpp/crushed_" + idKey + "_purified", input, output);
            }

            if (material.shouldGenerateRecipesFor(TagPrefix.dustImpure)) {
                ItemStack input = ChemicalHelper.get(TagPrefix.dustImpure, material);
                ItemStack output = ChemicalHelper.get(TagPrefix.dust, material);
                saveSplashingRecipe(provider, "ctpp/impure_" + idKey + "_purified", input, output);
            }

            if (material.shouldGenerateRecipesFor(TagPrefix.dustPure)) {
                ItemStack input = ChemicalHelper.get(TagPrefix.dustPure, material);
                ItemStack output = ChemicalHelper.get(TagPrefix.dust, material);
                saveSplashingRecipe(provider, "ctpp/pure_" + idKey + "_purified", input, output);
            }
        }
    }

    private static void saveSplashingRecipe(Consumer<FinishedRecipe> provider, String name,
                                            ItemStack input, ItemStack output) {
        if (input.isEmpty() || output.isEmpty() || ItemStack.isSameItem(input, output)) {
            return;
        }
        SplashingRecipeBuilder.builder(name)
                .input(input)
                .result(output)
                .save(provider);
    }
}
