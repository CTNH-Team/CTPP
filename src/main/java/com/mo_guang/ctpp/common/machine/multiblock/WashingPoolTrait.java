package com.mo_guang.ctpp.common.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableRecipeHandlerTrait;
import com.gregtechceu.gtceu.api.machine.trait.feature.IMultiblockMachineTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;
import com.gregtechceu.gtceu.api.recipe.ingredient.fluid.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.fluid.FluidStackMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.fluid.FluidTagMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.item.CircuitMapIngredient;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fluids.FluidStack;

import com.mo_guang.ctpp.registry.CreateMaterials;
import lombok.Getter;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.mo_guang.ctpp.common.machine.multiblock.OreWashingPoolMachine.*;

public final class WashingPoolTrait extends NotifiableRecipeHandlerTrait<FluidIngredient>
                                    implements IMultiblockMachineTrait {

    @Persisted
    @DescSynced
    @Getter
    private FluidStack water = FluidStack.EMPTY;
    @Persisted
    @DescSynced
    private int cleanliness;
    @DescSynced
    private boolean transferring;

    WashingPoolTrait(OreWashingPoolMachine machine) {
        super(machine);
    }

    public boolean distilled() {
        return water.getFluid() == GTMaterials.DistilledWater.getFluid();
    }

    public float purity() {
        return cleanliness / (float) MAX_CLEANLINESS;
    }

    int limit() {
        return water.getAmount() / WATER_PER_PARALLEL;
    }

    double chanceMultiplier() {
        return 0.5 + purity() + (distilled() ? 0.25 : 0);
    }

    void wash(int parallels) {
        int loss = Math.max(100, (int) Math.round(parallels * 1200.0 * WATER_PER_PARALLEL / water.getAmount()));
        cleanliness = Math.max(0, cleanliness - loss);
    }

    boolean exchange() {
        var groups = ((OreWashingPoolMachine) machine).getRecipeHandlerGroups();
        int amount = water.getAmount();
        int request = Math.min(TRANSFER_RATE_PER_TICK, MAX_WATER_CAPACITY - amount);
        Material type = distilled() ? GTMaterials.DistilledWater : GTMaterials.Water;
        if (amount == 0) type = firstWater(groups);
        int filled = transfer(groups, IO.IN, type, request);
        if (amount == 0 && filled == 0) {
            type = type == GTMaterials.Water ? GTMaterials.DistilledWater : GTMaterials.Water;
            filled = transfer(groups, IO.IN, type, request);
        }
        if (filled > 0) {
            cleanliness = (amount * cleanliness + filled * MAX_CLEANLINESS) / (amount + filled);
            amount += filled;
        }
        int drained = transfer(groups, IO.OUT, cleanliness == MAX_CLEANLINESS ? type : CreateMaterials.SEWAGE,
                Math.min(TRANSFER_RATE_PER_TICK, amount));
        transferring = filled + drained > 0;
        if (transferring) {
            amount -= drained;
            water = amount == 0 ? FluidStack.EMPTY : type.getFluid(amount);
            if (amount == 0) cleanliness = 0;
        }
        return transferring;
    }

    private Material firstWater(List<RecipeHandlerGroup> groups) {
        for (var group : groups) {
            var handlers = group.getInputHandlerMap().get(FluidRecipeCapability.CAP);
            if (handlers == null) continue;
            for (var handler : handlers) {
                if (handler == this) continue;
                for (var content : handler.getContents()) {
                    if (!(content instanceof FluidStack stack) || stack.isEmpty()) continue;
                    if (stack.getFluid() == GTMaterials.Water.getFluid()) return GTMaterials.Water;
                    if (stack.getFluid() == GTMaterials.DistilledWater.getFluid()) return GTMaterials.DistilledWater;
                }
            }
        }
        return GTMaterials.Water;
    }

    private int transfer(List<RecipeHandlerGroup> groups, IO io, Material fluid, int amount) {
        if (amount <= 0) return 0;
        List<FluidIngredient> left = new ArrayList<>(List.of(FluidIngredient.of(fluid, amount)));
        for (var group : groups) {
            var handlers = (io == IO.IN ? group.getInputHandlerMap() : group.getOutputHandlerMap())
                    .get(FluidRecipeCapability.CAP);
            if (handlers == null) continue;
            for (var handler : handlers) {
                if (handler == this) continue;
                handler.handleRecipe(io, null, left, false);
                if (left.isEmpty()) return amount;
            }
        }
        return amount - left.get(0).getAmount();
    }

    @Override
    public void onStructureInvalid() {
        transferring = false;
    }

    @Override
    public void onPartUnload() {
        transferring = false;
    }

    @Override
    public void onWorkAllowedChanged(boolean allowed) {
        if (!allowed) transferring = false;
    }

    // Lookup only: pool water selects a mode, not a consumable input.
    @Override
    public IO getHandlerIO() {
        return IO.IN;
    }

    @Override
    public FluidRecipeCapability getCapability() {
        return FluidRecipeCapability.CAP;
    }

    @Override
    public List<Object> getContents() {
        return water.isEmpty() ? List.of() : List.of(water);
    }

    @Override
    public double getTotalContentAmount() {
        return water.getAmount();
    }

    @Override
    public boolean handleRecipe(IO io, GTRecipe recipe, List<FluidIngredient> left, boolean simulate) {
        return false;
    }

    @Override
    public List<AbstractMapIngredient> getMapIngredients() {
        if (water.isEmpty()) return List.of();
        var keys = new ArrayList<>(FluidStackMapIngredient.from(water));
        keys.addAll(FluidTagMapIngredient.from(water));
        if (!distilled()) keys.addAll(CircuitMapIngredient.from(1));
        return keys;
    }

    void describe(Consumer<Component> add) {
        var type = water.isEmpty() ? waterTypeNone : distilled() ? waterTypeDistilled : waterTypeWater;
        add.accept(waterInfo.translate(type.translate(), water.getAmount(), MAX_WATER_CAPACITY));
        add.accept(cleanlinessInfo.translate(decimal(cleanliness / 100.0)));
        add.accept(maxParallelInfo.translate(limit(), MAX_PARALLELS));
        add.accept(byproductChanceInfo.translate(decimal(chanceMultiplier())));
        if (transferring) add.accept(transferringFluidInfo.translate());
    }

    @Override
    public void appendJadeTooltip(CompoundTag data, ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (((OreWashingPoolMachine) machine).isFormed()) describe(tooltip::add);
    }
}
