package com.mo_guang.ctpp.common.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;
import com.gregtechceu.gtceu.api.recipe.ingredient.IChancedIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.ChancedItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.api.StressRecipeCapability;
import tech.vixhentx.mcmod.ctnhlib.api.CrossParallelRecipeLogic;

import static com.mo_guang.ctpp.common.machine.multiblock.OreWashingPoolMachine.*;

public final class OreWashingPoolRecipeLogic extends CrossParallelRecipeLogic {

    private final OreWashingPoolMachine controller;

    OreWashingPoolRecipeLogic(OreWashingPoolMachine controller) {
        super(controller);
        this.controller = controller;
    }

    private WashingPoolTrait pool() {
        return controller.getTraitOrThrow(WashingPoolTrait.class);
    }

    private Component blocked() {
        if (pool().limit() == 0) return insufficientWater.translate(FormattingUtil.formatNumbers(WATER_PER_PARALLEL));
        if (!controller.speedConsistent) return sameSpeedRequired.translate();
        if (Math.abs(controller.speed) < MIN_RPM)
            return insufficientRpm.translate(FormattingUtil.formatNumbers(MIN_RPM));
        float requiredStress = controller.requiredStress();
        if (controller.getTotalInputStress() < requiredStress)
            return insufficientStress.translate(FormattingUtil.formatNumbers(requiredStress));
        return null;
    }

    @Override
    public void findAndHandleRecipe() {
        failureReasonsMap.clear();
        if (pool().exchange()) return;
        var reason = blocked();
        if (reason != null) failureReasonsMap.put(CTPP.id("ore_washing_pool/check"), reason);
        else super.findAndHandleRecipe();
    }

    @Override
    public void handleRecipeWorking() {
        var reason = blocked();
        if (reason == null) super.handleRecipeWorking();
        else {
            setWaiting(reason);
            regressRecipe();
        }
    }

    @Override
    public boolean tyrMergeMatchedRecipe(GTRecipeDefinition match, RecipeHandlerGroup group) {
        if (mergedRecipe != null && mergedRecipe.parallels >= pool().limit()) return false;
        var fluids = match.getInputContents(FluidRecipeCapability.CAP);
        if (fluids.size() != 1 || !match.getOutputContents(FluidRecipeCapability.CAP).isEmpty()) return false;
        var fluid = fluids.get(0);
        if (!fluid.test(pool().getWater()) ||
                fluid.test((pool().distilled() ? GTMaterials.Water : GTMaterials.DistilledWater).getFluid(1000)))
            return false;
        var inputs = match.getInputContents(ItemRecipeCapability.CAP);
        if (inputs.stream().allMatch(IntCircuitIngredient.class::isInstance) ||
                inputs.stream().anyMatch(i -> i instanceof IntCircuitIngredient c && c.getConfiguration() == 2))
            return false;
        var outputs = match.getOutputContents(ItemRecipeCapability.CAP);
        if (outputs.isEmpty()) return false;
        if (!pool().distilled() && outputs.size() < 2 &&
                outputs.stream().noneMatch(ChancedItemIngredient.class::isInstance))
            return false;
        return super.tyrMergeMatchedRecipe(match, group);
    }

    @Override
    protected ActionResult matchRecipe(GTRecipe recipe, RecipeHandlerGroup group) {
        recipe.inputs.remove(FluidRecipeCapability.CAP);
        recipe.tickInputs.remove(EURecipeCapability.CAP);
        recipe.getInputContents(ItemRecipeCapability.CAP).removeIf(IntCircuitIngredient.class::isInstance);
        recipe.duration = controller.cycleTicks(pool());
        double multiplier = pool().chanceMultiplier();
        recipe.getOutputContents(ItemRecipeCapability.CAP).replaceAll(out -> {
            if (!(out instanceof ChancedItemIngredient chance) || chance.getChance() <= 0 ||
                    chance.getChance() >= IChancedIngredient.MAX_CHANCE)
                return out;
            return chance.copyWithChance(
                    Mth.clamp((int) Math.round(chance.getChance() * multiplier), 1, IChancedIngredient.MAX_CHANCE));
        });

        int remaining = pool().limit() - (mergedRecipe == null ? 0 : mergedRecipe.parallels);
        int count = Math.max(1, ParallelLogic.getParallelAmount(group, recipe, remaining, false));
        // Lib consumes each accepted input immediately. Reserve space for previous outputs before accepting another.
        if (mergedRecipe != null && !group.getOutputVoid().test(ItemRecipeCapability.CAP)) {
            while (count > 0) {
                var batch = mergedRecipe.outputs.copyAndAppend(recipe.outputs.copyWithMultiplier(count));
                var result = RecipeHelper.handleRecipe(group, recipe, IO.OUT, batch, true);
                if (result.isSuccess()) break;
                if (--count == 0) return result;
            }
        }
        recipe.parallels = count;
        recipe.multiplyInputs(count);
        recipe.multiplyOutputs(count);
        if (mergedRecipe == null) recipe.inputs.add(StressRecipeCapability.CAP, controller.requiredStress());
        if (group.getOutputVoid().test(ItemRecipeCapability.CAP)) {
            var input = RecipeHelper.handleRecipe(group, recipe, IO.IN, recipe.inputs, true);
            return input.isSuccess() ? RecipeHelper.matchTickRecipe(group, recipe) : input;
        }
        return super.matchRecipe(recipe, group);
    }

    @Override
    public void onRecipeFinish() {
        if (lastRecipe != null) pool().wash(lastRecipe.parallels);
        recipeDirty = true;
        super.onRecipeFinish();
    }
}
