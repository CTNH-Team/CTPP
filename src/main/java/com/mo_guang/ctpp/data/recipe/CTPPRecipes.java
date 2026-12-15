package com.mo_guang.ctpp.data.recipe;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.common.data.*;
import com.gregtechceu.gtceu.data.recipe.CraftingComponent;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.registry.CTPPMachines;
import com.simibubi.create.AllBlocks;
import com.tterrag.registrate.util.entry.ItemProviderEntry;

import java.util.Arrays;
import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.data.recipe.GTCraftingComponents.*;
import static com.gregtechceu.gtceu.data.recipe.GTCraftingComponents.HULL;

public class CTPPRecipes {

    public static void init(Consumer<FinishedRecipe> provider) {
        BigDamRecipes.init(provider);
        ItemRecipes.init(provider);
        KineticSteamTurbineRecipes.init(provider);
        SeaweedFarmRecipes.init(provider);
        SmashingFactoryRecipes.init(provider);
        WindmillControlRecipes.init(provider);
        KineticGeneratorRecipes.init(provider);
        BoomOfCreateRecipes.init(provider);

        ToolRecipes.init(provider);
        PlaceableEmitterRecipes.init(provider);
        // MetaTileEntityLoader.registerMachineRecipe(provider, false, CTPPMachines.KINETIC_MIXER, "GRG", "GEG", "CMC",
        // "M", HULL, "R",
        // ROTOR, "C", AllItems.PRECISION_MECHANISM, "G", GLASS, "E", AllBlocks.SHAFT);
        registerMachineRecipe(provider, false, CTPPMachines.ELECTRIC_GEAR_BOX_2A, "WMW", "RER", "CHC", 'H', HULL,
                'C', CIRCUIT, 'E', AllBlocks.SHAFT.asItem(), 'W', CABLE, 'M', MOTOR, 'R', ROTOR);
        registerMachineRecipe(provider, false, CTPPMachines.ELECTRIC_GEAR_BOX_8A, "WMW", "RER", "CHC", 'H', HULL,
                'C', CIRCUIT, 'E', AllBlocks.SHAFT.asItem(), 'W', CABLE_QUAD, 'M', MOTOR, 'R', ROTOR);
        registerMachineRecipe(provider, false, CTPPMachines.ELECTRIC_GEAR_BOX_16A, "WMW", "RER", "CHC", 'H', HULL,
                'C', CIRCUIT, 'E', AllBlocks.SHAFT.asItem(), 'W', CABLE_OCT, 'M', MOTOR, 'R', ROTOR);
        registerMachineRecipe(provider, false, CTPPMachines.ELECTRIC_GEAR_BOX_32A, "WMW", "RER", "CHC", 'H', HULL,
                'C', CIRCUIT, 'E', AllBlocks.SHAFT.asItem(), 'W', CABLE_HEX, 'M', MOTOR, 'R', ROTOR);
        registerMachineRecipe(provider, true, CTPPMachines.KINETIC_INPUT_BOX, "S", "H", 'S',
                AllBlocks.SHAFT.asStack(), 'H', HULL);
        registerMachineRecipe(provider, true, CTPPMachines.KINETIC_OUTPUT_BOX, "H", "S", 'S',
                AllBlocks.SHAFT.asStack(), 'H', HULL);
        registerMachineRecipe(provider, false, "kinetic_input_box_to_output_", CTPPMachines.KINETIC_INPUT_BOX, "d", "H",
                'H', CTPPMachines.KINETIC_OUTPUT_BOX);
        registerMachineRecipe(provider, false, "kinetic_output_box_to_input_", CTPPMachines.KINETIC_OUTPUT_BOX, "d",
                "H", 'H', CTPPMachines.KINETIC_INPUT_BOX);

        registerMachineRecipe(provider, false, CTPPMachines.MECHANICAL_UPGRADE_BUS,
                "ABA",
                "DCD",
                "AEA",
                'A', PLATE,
                'B', EMITTER,
                'C', HULL,
                'D', Items.GLASS_PANE.getDefaultInstance(),
                'E', SENSOR);

        // Trading machines: glass display and emitter on top, item handling in the middle, fluid pumps below.
        registerMachineRecipe(provider, false, CTPPMachines.MARKET,
                "GEG",
                "RHR",
                "PCP",
                'G', GLASS,
                'E', EMITTER,
                'R', ROBOT_ARM,
                'H', HULL,
                'P', PUMP,
                'C', CIRCUIT);
        registerMachineRecipe(provider, false, new MachineDefinition[] { CTPPMachines.KINETIC_MARKET },
                "GMG",
                "FAF",
                "PSP",
                'G', Items.GLASS.getDefaultInstance(),
                'M', AllBlocks.MECHANICAL_ARM.asStack(),
                'F', AllBlocks.ANDESITE_FUNNEL.asStack(),
                'A', AllBlocks.ANDESITE_CASING.asStack(),
                'P', AllBlocks.MECHANICAL_PUMP.asStack(),
                'S', AllBlocks.SHAFT.asStack());
    }

    public static void registerMachineRecipe(Consumer<FinishedRecipe> provider, boolean setMaterialInfoData,
                                             MachineDefinition[] machines, Object... recipe) {
        registerMachineRecipe(provider, setMaterialInfoData, "", machines, recipe);
    }

    public static void registerMachineRecipe(Consumer<FinishedRecipe> provider,
                                             boolean setMaterialInfoData,
                                             String prefix,
                                             MachineDefinition[] machines,
                                             Object... recipe) {
        for (MachineDefinition machine : machines) {

            // Needed to skip certain tiers if not enabled.
            // Leaves UHV+ machine recipes to be implemented by addons.
            if (machine != null) {
                Object[] prepRecipe = prepareRecipe(machine.getTier(), Arrays.copyOf(recipe, recipe.length));
                if (prepRecipe == null) {
                    return;
                }
                VanillaRecipeHelper.addShapedRecipe(provider, setMaterialInfoData, CTPP.id(prefix + machine.getName()),
                        machine.asStack(),
                        prepRecipe);
            }
        }
    }

    private static Object[] prepareRecipe(int tier, Object... recipe) {
        for (int i = 0; i < recipe.length; i++) {
            if (recipe[i] instanceof CraftingComponent) {
                Object component = ((CraftingComponent) recipe[i]).get(tier);
                recipe[i] = component;
            } else if (recipe[i] instanceof MachineDefinition[] machines) {
                recipe[i] = machines[tier].asStack();
            } else if (recipe[i] instanceof Item item) {
                recipe[i] = new ItemStack(item);
            } else if (recipe[i] instanceof Block block) {
                recipe[i] = new ItemStack(block);
            } else if (recipe[i] instanceof ItemProviderEntry<?> itemEntry) {
                recipe[i] = itemEntry.asStack();
            }
        }
        return recipe;
    }
}
