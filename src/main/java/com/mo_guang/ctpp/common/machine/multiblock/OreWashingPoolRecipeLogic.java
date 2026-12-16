package com.mo_guang.ctpp.common.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentListMap;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;
import com.gregtechceu.gtceu.api.recipe.ingredient.IChancedIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.fluid.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.ChancedItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.ItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.SimpleItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.item.SimpleTagIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.fluid.FluidStackMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.fluid.FluidTagMapIngredient;
import com.gregtechceu.gtceu.api.recipe.lookup.ingredient.item.CircuitMapIngredient;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.api.StressRecipeCapability;
import com.mo_guang.ctpp.common.machine.multiblock.OreWashingPoolMachine.WaterType;
import com.mo_guang.ctpp.registry.CreateMaterials;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerList.UNDYED;

public class OreWashingPoolRecipeLogic extends RecipeLogic {

    private static final int VIRTUAL_WATER_AMOUNT = 1_000_000;
    private static final ResourceLocation KINETIC_FAILURE_ID = CTPP.id("ore_washing_pool/kinetic_check");
    private static final ResourceLocation WATER_FAILURE_ID = CTPP.id("ore_washing_pool/water_check");

    private final OreWashingPoolMachine poolMachine;

    @Persisted
    private int activeParallels = 0;

    public OreWashingPoolRecipeLogic(OreWashingPoolMachine machine) {
        super(machine);
        this.poolMachine = machine;
    }

    @Override
    public void reset() {
        super.reset();
        activeParallels = 0;
        poolMachine.setTransferringFluid(false);
    }

    @Override
    public RecipeHandlerGroup getLastGroup() {
        if (lastGroup == null) {
            var groups = machine.getRecipeHandlerGroups();
            if (groups.isEmpty()) {
                return RecipeHandlerGroup.EMPTY;
            }
            lastGroup = groups.stream()
                    .filter(group -> group.getColor() == lastGroupColor)
                    .findFirst()
                    .orElse(groups.get(0));
        }
        return lastGroup;
    }

    @Override
    public void serverTick() {
        if (!poolMachine.isFormed()) {
            poolMachine.setTransferringFluid(false);
            return;
        }
        poolMachine.refreshKineticState();

        if (!isSuspend()) {
            if (!isIdle() && lastRecipe != null) {
                poolMachine.setTransferringFluid(false);
                if (progress < duration) {
                    handleRecipeWorking();
                }
                if (progress >= duration) {
                    onRecipeFinish();
                }
            } else {
                if (isWorkingEnabled()) {
                    if (handleBetweenCycleFluidIO()) {
                        poolMachine.setTransferringFluid(true);
                        lastRecipe = null;
                        lastOriginRecipe = null;
                        setStatus(Status.IDLE);
                        return;
                    }
                    poolMachine.setTransferringFluid(false);
                    findAndHandleRecipe();
                } else {
                    poolMachine.setTransferringFluid(false);
                }
                if (isIdle() && !machine.keepSubscribing()) {
                    unsubscribeTick();
                }
            }
        } else {
            poolMachine.setTransferringFluid(false);
            unsubscribeTick();
        }
    }

    @Override
    public void handleRecipeWorking() {
        assert lastRecipe != null;
        if (!poolMachine.isSpeedConsistent()) {
            setWaiting(KineticWorkableMultiblockMachine.sameSpeedRequired.translate());
            regressRecipe();
            return;
        }
        if (Math.abs(poolMachine.getSpeed()) < OreWashingPoolMachine.MIN_RPM) {
            setWaiting(OreWashingPoolMachine.insufficientRpm
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.MIN_RPM)));
            regressRecipe();
            return;
        }
        if (poolMachine.getTotalInputStress() < OreWashingPoolMachine.REQUIRED_STRESS) {
            setWaiting(OreWashingPoolMachine.insufficientStress
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.REQUIRED_STRESS)));
            regressRecipe();
            return;
        }
        if (poolMachine.getWaterAmount() < OreWashingPoolMachine.WATER_PER_PARALLEL ||
                poolMachine.getWaterType() == WaterType.NONE) {
            setWaiting(OreWashingPoolMachine.insufficientWater
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.WATER_PER_PARALLEL)));
            regressRecipe();
            return;
        }
        super.handleRecipeWorking();
    }

    @Override
    public void onRecipeFinish() {
        machine.afterWorking();
        if (lastRecipe != null) {
            handleRecipeIO(lastRecipe, IO.OUT);

            int washedParallels = activeParallels > 0 ? activeParallels : Math.max(1, lastRecipe.parallels);
            int currentWater = poolMachine.getWaterAmount();
            if (currentWater > 0) {
                int loss = Math.max(100,
                        (int) Math.round(washedParallels * 1000.0 * 1200.0 / Math.max(1000, currentWater)));
                int newCleanliness = Math.max(0, poolMachine.getCleanliness() - loss);
                poolMachine.setWaterState(currentWater, poolMachine.getWaterType(), newCleanliness);
            }

            if (suspendAfterFinish) {
                setStatus(Status.SUSPEND);
                suspendAfterFinish = false;
            } else {
                // Always return to IDLE so the next tick passes through the between-cycle fluid I/O gate
                setStatus(Status.IDLE);
            }
        }
        activeParallels = 0;
        progress = 0;
        duration = 0;
        lastRecipe = null;
        lastOriginRecipe = null;
        recipeDirty = true;
    }

    private boolean handleBetweenCycleFluidIO() {
        boolean didTransfer = false;

        int waterAmount = poolMachine.getWaterAmount();
        WaterType waterType = poolMachine.getWaterType();
        int cleanliness = poolMachine.getCleanliness();

        // 1. Intake
        if (waterAmount < OreWashingPoolMachine.MAX_WATER_CAPACITY) {
            List<IRecipeHandler<FluidIngredient>> inHandlers = collectFluidHandlers(IO.IN);
            if (!inHandlers.isEmpty()) {
                int maxPull = Math.min(OreWashingPoolMachine.TRANSFER_RATE_PER_TICK,
                        OreWashingPoolMachine.MAX_WATER_CAPACITY - waterAmount);
                if (waterAmount == 0) {
                    WaterType preferred = detectFirstAvailableWaterType(inHandlers);
                    WaterType firstTry = preferred != WaterType.NONE ? preferred : WaterType.WATER;
                    WaterType secondTry = firstTry == WaterType.WATER ? WaterType.DISTILLED_WATER : WaterType.WATER;

                    int pulled = pullFluid(inHandlers, materialForWaterType(firstTry), maxPull);
                    WaterType pulledType = firstTry;
                    if (pulled <= 0) {
                        pulled = pullFluid(inHandlers, materialForWaterType(secondTry), maxPull);
                        pulledType = secondTry;
                    }
                    if (pulled > 0) {
                        waterAmount = pulled;
                        waterType = pulledType;
                        cleanliness = OreWashingPoolMachine.MAX_CLEANLINESS;
                        poolMachine.setWaterState(waterAmount, waterType, cleanliness);
                        didTransfer = true;
                    }
                } else if (waterType != WaterType.NONE) {
                    int pulled = pullFluid(inHandlers, materialForWaterType(waterType), maxPull);
                    if (pulled > 0) {
                        int oldAmount = waterAmount;
                        int newAmount = oldAmount + pulled;
                        // Integer floor ensures diluting dirty water never jumps to 100.00%
                        int newCleanliness = (int) (((long) oldAmount * cleanliness +
                                (long) pulled * OreWashingPoolMachine.MAX_CLEANLINESS) / newAmount);
                        waterAmount = newAmount;
                        cleanliness = newCleanliness;
                        poolMachine.setWaterState(waterAmount, waterType, cleanliness);
                        didTransfer = true;
                    }
                }
            }
        }

        // 2. Outtake
        if (waterAmount > 0 && waterType != WaterType.NONE) {
            List<IRecipeHandler<FluidIngredient>> outHandlers = collectFluidHandlers(IO.OUT);
            if (!outHandlers.isEmpty()) {
                int maxPush = Math.min(OreWashingPoolMachine.TRANSFER_RATE_PER_TICK, waterAmount);
                Material outputFluidMaterial;
                if (cleanliness >= OreWashingPoolMachine.MAX_CLEANLINESS) {
                    outputFluidMaterial = materialForWaterType(waterType);
                } else {
                    outputFluidMaterial = CreateMaterials.SEWAGE;
                }
                int pushed = pushFluid(outHandlers, outputFluidMaterial, maxPush);
                if (pushed > 0) {
                    waterAmount -= pushed;
                    if (waterAmount <= 0) {
                        waterAmount = 0;
                        waterType = WaterType.NONE;
                        cleanliness = 0;
                    }
                    poolMachine.setWaterState(waterAmount, waterType, cleanliness);
                    didTransfer = true;
                }
            }
        }

        return didTransfer;
    }

    private List<IRecipeHandler<FluidIngredient>> collectFluidHandlers(IO io) {
        Set<IRecipeHandler<FluidIngredient>> unique = new ReferenceLinkedOpenHashSet<>();
        for (RecipeHandlerGroup group : machine.getRecipeHandlerGroups()) {
            List<IRecipeHandler<FluidIngredient>> handlers = (io == IO.IN ? group.getInputHandlerMap() :
                    group.getOutputHandlerMap()).get(FluidRecipeCapability.CAP);
            if (handlers != null) {
                for (IRecipeHandler<FluidIngredient> handler : handlers) {
                    if (handler.getHandlerIO() == io) {
                        unique.add(handler);
                    }
                }
            }
        }
        return new ArrayList<>(unique);
    }

    private WaterType detectFirstAvailableWaterType(List<IRecipeHandler<FluidIngredient>> inHandlers) {
        Fluid waterFluid = GTMaterials.Water.getFluid();
        Fluid distilledFluid = GTMaterials.DistilledWater.getFluid();
        for (IRecipeHandler<FluidIngredient> handler : inHandlers) {
            for (Object content : handler.getContents()) {
                if (content instanceof FluidStack stack && !stack.isEmpty()) {
                    if (stack.getFluid() == distilledFluid) {
                        return WaterType.DISTILLED_WATER;
                    }
                    if (stack.getFluid() == waterFluid) {
                        return WaterType.WATER;
                    }
                }
            }
        }
        return WaterType.NONE;
    }

    private Material materialForWaterType(WaterType waterType) {
        return waterType == WaterType.DISTILLED_WATER ? GTMaterials.DistilledWater : GTMaterials.Water;
    }

    private int pullFluid(List<IRecipeHandler<FluidIngredient>> inHandlers, Material fluidMaterial, int requested) {
        if (requested <= 0) {
            return 0;
        }
        List<FluidIngredient> left = new ArrayList<>(1);
        left.add(FluidIngredient.of(fluidMaterial, requested));
        for (IRecipeHandler<FluidIngredient> handler : inHandlers) {
            handler.handleRecipe(IO.IN, null, left, false);
            if (left.isEmpty()) {
                break;
            }
        }
        int remaining = left.isEmpty() ? 0 : left.get(0).getAmount();
        return Math.max(0, requested - remaining);
    }

    private int pushFluid(List<IRecipeHandler<FluidIngredient>> outHandlers, Material fluidMaterial, int requested) {
        if (requested <= 0) {
            return 0;
        }
        List<FluidIngredient> left = new ArrayList<>(1);
        left.add(FluidIngredient.of(fluidMaterial, requested));
        for (IRecipeHandler<FluidIngredient> handler : outHandlers) {
            handler.handleRecipe(IO.OUT, null, left, false);
            if (left.isEmpty()) {
                break;
            }
        }
        int remaining = left.isEmpty() ? 0 : left.get(0).getAmount();
        return Math.max(0, requested - remaining);
    }

    @Override
    public void findAndHandleRecipe() {
        failureReasonsMap.clear();
        recipeDirty = false;
        lastRecipe = null;
        lastOriginRecipe = null;

        List<RecipeHandlerGroup> groups = machine.getRecipeHandlerGroups();
        if (!hasAnyInputItems(groups)) {
            return;
        }

        int maxParallels = poolMachine.getMaxParallels();
        WaterType waterType = poolMachine.getWaterType();
        if (maxParallels < 1 || waterType == WaterType.NONE) {
            failureReasonsMap.put(WATER_FAILURE_ID, OreWashingPoolMachine.insufficientWater
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.WATER_PER_PARALLEL)));
            return;
        }

        if (!poolMachine.isSpeedConsistent()) {
            failureReasonsMap.put(KINETIC_FAILURE_ID, KineticWorkableMultiblockMachine.sameSpeedRequired.translate());
            return;
        }
        if (Math.abs(poolMachine.getSpeed()) < OreWashingPoolMachine.MIN_RPM) {
            failureReasonsMap.put(KINETIC_FAILURE_ID, OreWashingPoolMachine.insufficientRpm
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.MIN_RPM)));
            return;
        }
        if (poolMachine.getTotalInputStress() < OreWashingPoolMachine.REQUIRED_STRESS) {
            failureReasonsMap.put(KINETIC_FAILURE_ID, OreWashingPoolMachine.insufficientStress
                    .translate(FormattingUtil.formatNumbers(OreWashingPoolMachine.REQUIRED_STRESS)));
            return;
        }

        FluidStack virtualWater = materialForWaterType(waterType).getFluid(VIRTUAL_WATER_AMOUNT);
        double chanceMult = poolMachine.getByproductChanceMultiplier();

        for (RecipeHandlerGroup physicalGroup : groups) {
            List<IRecipeHandler<ItemIngredient>> physicalItemInputs = physicalGroup.getInputHandlerMap()
                    .get(ItemRecipeCapability.CAP);
            if (physicalItemInputs == null || physicalItemInputs.isEmpty()) {
                continue;
            }

            RecipeHandlerGroup lookupGroup = buildLookupGroup(physicalItemInputs, virtualWater, waterType);
            Set<ResourceLocation> seenRecipeIds = new HashSet<>();

            var iterator = GTRecipeTypes.ORE_WASHER_RECIPES.getRecipeIterator(lookupGroup,
                    def -> seenRecipeIds.add(def.id) && isEligibleOreWasherRecipe(def, waterType));
            if (iterator == null) {
                continue;
            }

            boolean voidItems = physicalGroup.getOutputVoid().test(ItemRecipeCapability.CAP);
            List<ItemIngredient> accumulatedInputs = new ArrayList<>();
            List<ItemIngredient> accumulatedOutputs = new ArrayList<>();
            int totalParallels = 0;
            int remainingParallels = maxParallels;
            ActionResult lastFailure = null;
            ResourceLocation lastFailedId = null;

            while (remainingParallels > 0 && iterator.hasNext()) {
                GTRecipeDefinition def = iterator.next();
                GTRecipe candidate = prepareCandidate(def);
                if (candidate == null) {
                    continue;
                }

                ActionResult condResult = RecipeHelper.checkConditions(candidate, this);
                if (!condResult.isSuccess()) {
                    lastFailure = condResult;
                    lastFailedId = def.id;
                    continue;
                }

                int upper = Math.min(remainingParallels,
                        ItemRecipeCapability.CAP.getMaxParallelByInput(physicalGroup, candidate, remainingParallels,
                                false));
                if (upper <= 0) {
                    continue;
                }

                List<ItemIngredient> baseInputs = candidate.getInputContents(ItemRecipeCapability.CAP);
                List<ItemIngredient> baseOutputs = candidate.getOutputContents(ItemRecipeCapability.CAP);

                int accepted = findMaxFittingParallel(physicalGroup, candidate, accumulatedInputs, accumulatedOutputs,
                        baseInputs, baseOutputs, upper, chanceMult, voidItems);
                if (accepted <= 0) {
                    ActionResult outSim = simulateCandidateFailure(physicalGroup, candidate, accumulatedInputs,
                            accumulatedOutputs, baseInputs, baseOutputs, chanceMult, voidItems);
                    if (!outSim.isSuccess()) {
                        lastFailure = outSim;
                        lastFailedId = def.id;
                    }
                    continue;
                }

                for (ItemIngredient ing : baseInputs) {
                    mergeItemIngredient(accumulatedInputs, ing.copyWithMultiplier(accepted));
                }
                for (ItemIngredient scaledOut : scaleAndBoostOutputs(baseOutputs, accepted, chanceMult)) {
                    mergeItemIngredient(accumulatedOutputs, scaledOut);
                }

                totalParallels += accepted;
                remainingParallels -= accepted;
            }

            if (totalParallels <= 0) {
                if (lastFailure != null && lastFailure.reason() != null && lastFailedId != null) {
                    failureReasonsMap.put(lastFailedId, lastFailure.reason());
                }
                continue;
            }

            ContentListMap mergedInputs = new ContentListMap();
            mergedInputs.put(ItemRecipeCapability.CAP, accumulatedInputs);
            mergedInputs.put(StressRecipeCapability.CAP,
                    new ArrayList<>(List.of(OreWashingPoolMachine.REQUIRED_STRESS)));

            ContentListMap mergedOutputs = new ContentListMap();
            mergedOutputs.put(ItemRecipeCapability.CAP, accumulatedOutputs);

            GTRecipe mergedRecipe = new GTRecipe(
                    GTRecipeTypes.ORE_WASHER_RECIPES,
                    CTPP.id("ore_washing_pool/merged/" + Long.toUnsignedString(GTValues.RNG.nextLong())),
                    mergedInputs,
                    mergedOutputs,
                    new ContentListMap(),
                    new ContentListMap(),
                    new ArrayList<>(),
                    new CompoundTag(),
                    GTValues.LV,
                    poolMachine.getFixedDuration(),
                    GTRecipeTypes.ORE_WASHER_RECIPES.getCategory());
            mergedRecipe.parallels = totalParallels;

            lastGroup = physicalGroup;
            if (physicalGroup.getColor() != UNDYED) {
                lastGroupColor = physicalGroup.getColor();
            }

            Component failReason = poolMachine.beforeWorking(mergedRecipe);
            if (failReason != null) {
                failureReasonsMap.put(mergedRecipe.id, failReason);
                return;
            }

            // Simulate full inputs (items + stress) and outputs (when not voiding) before atomic consumption
            ActionResult simIn = RecipeHelper.handleRecipe(physicalGroup, mergedRecipe, IO.IN, mergedRecipe.inputs,
                    true);
            if (!simIn.isSuccess()) {
                if (simIn.reason() != null) {
                    failureReasonsMap.put(mergedRecipe.id, simIn.reason());
                }
                continue;
            }
            if (!voidItems) {
                ActionResult simOut = RecipeHelper.handleRecipe(physicalGroup, mergedRecipe, IO.OUT,
                        mergedRecipe.outputs, true);
                if (!simOut.isSuccess()) {
                    if (simOut.reason() != null) {
                        failureReasonsMap.put(mergedRecipe.id, simOut.reason());
                    }
                    continue;
                }
            }

            ActionResult handledIO = handleRecipeIO(mergedRecipe, IO.IN);
            if (handledIO.isSuccess()) {
                failureReasonsMap.clear();
                recipeDirty = false;
                lastRecipe = mergedRecipe;
                activeParallels = totalParallels;
                progress = 0;
                duration = mergedRecipe.duration;
                setStatus(Status.WORKING);
                return;
            } else if (handledIO.reason() != null) {
                failureReasonsMap.put(mergedRecipe.id, handledIO.reason());
            }
        }
    }

    private boolean hasAnyInputItems(List<RecipeHandlerGroup> groups) {
        for (RecipeHandlerGroup group : groups) {
            List<IRecipeHandler<ItemIngredient>> handlers = group.getInputHandlerMap().get(ItemRecipeCapability.CAP);
            if (handlers == null) {
                continue;
            }
            for (IRecipeHandler<ItemIngredient> handler : handlers) {
                if (!handler.shouldSearchContent()) {
                    continue;
                }
                for (Object content : handler.getContents()) {
                    if (content instanceof ItemStack stack && !stack.isEmpty() &&
                            !stack.is(GTItems.PROGRAMMED_CIRCUIT.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private RecipeHandlerGroup buildLookupGroup(List<IRecipeHandler<ItemIngredient>> physicalItemInputs,
                                                FluidStack virtualWater,
                                                WaterType waterType) {
        RecipeHandlerGroup lookupGroup = new RecipeHandlerGroup();
        lookupGroup.addHandlers(physicalItemInputs);
        lookupGroup.addHandlers(List.of(new VirtualWaterHandler(virtualWater)));
        if (waterType == WaterType.WATER) {
            lookupGroup.addHandlers(List.of(new VirtualCircuitHandler(1)));
        }
        return lookupGroup;
    }

    private boolean isEligibleOreWasherRecipe(GTRecipeDefinition def, WaterType waterType) {
        if (!def.getOutputContents(FluidRecipeCapability.CAP).isEmpty()) {
            return false;
        }

        List<ItemIngredient> itemInputs = def.getInputContents(ItemRecipeCapability.CAP);
        boolean hasNonCircuitItemInput = false;
        for (ItemIngredient ingredient : itemInputs) {
            if (ingredient instanceof IntCircuitIngredient circuit) {
                if (circuit.getConfiguration() == 2) {
                    return false;
                }
            } else {
                hasNonCircuitItemInput = true;
            }
        }
        if (!hasNonCircuitItemInput) {
            return false;
        }

        List<FluidIngredient> fluidInputs = def.getInputContents(FluidRecipeCapability.CAP);
        if (fluidInputs.size() != 1) {
            return false;
        }
        FluidIngredient fluidInput = fluidInputs.get(0);
        FluidStack waterProbe = GTMaterials.Water.getFluid(1000);
        FluidStack distilledProbe = GTMaterials.DistilledWater.getFluid(1000);
        boolean acceptsWater = fluidInput.test(waterProbe);
        boolean acceptsDistilled = fluidInput.test(distilledProbe);

        if (waterType == WaterType.WATER) {
            if (!acceptsWater || acceptsDistilled) {
                return false;
            }
            List<ItemIngredient> itemOutputs = def.getOutputContents(ItemRecipeCapability.CAP);
            if (itemOutputs.size() >= 2) {
                return true;
            }
            for (ItemIngredient out : itemOutputs) {
                if (out instanceof ChancedItemIngredient) {
                    return true;
                }
            }
            return false;
        } else if (waterType == WaterType.DISTILLED_WATER) {
            return acceptsDistilled && !acceptsWater;
        }
        return false;
    }

    private GTRecipe prepareCandidate(GTRecipeDefinition def) {
        GTRecipe candidate = def.toRuntime();
        candidate.inputs.remove(FluidRecipeCapability.CAP);
        candidate.tickInputs.remove(EURecipeCapability.CAP);

        List<ItemIngredient> rawItemInputs = candidate.getInputContents(ItemRecipeCapability.CAP);
        List<ItemIngredient> strippedItemInputs = new ArrayList<>(rawItemInputs.size());
        for (ItemIngredient ing : rawItemInputs) {
            if (!(ing instanceof IntCircuitIngredient)) {
                strippedItemInputs.add(ing);
            }
        }
        if (strippedItemInputs.isEmpty()) {
            return null;
        }
        candidate.inputs.put(ItemRecipeCapability.CAP, strippedItemInputs);
        return candidate;
    }

    private int findMaxFittingParallel(RecipeHandlerGroup physicalGroup,
                                       GTRecipe candidate,
                                       List<ItemIngredient> accumulatedInputs,
                                       List<ItemIngredient> accumulatedOutputs,
                                       List<ItemIngredient> baseInputs,
                                       List<ItemIngredient> baseOutputs,
                                       int upper,
                                       double chanceMult,
                                       boolean voidItems) {
        int lo = 0;
        int hi = upper;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (canFitMergedBatch(physicalGroup, candidate, accumulatedInputs, accumulatedOutputs,
                    baseInputs, baseOutputs, mid, chanceMult, voidItems)) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    private boolean canFitMergedBatch(RecipeHandlerGroup physicalGroup,
                                      GTRecipe candidate,
                                      List<ItemIngredient> accumulatedInputs,
                                      List<ItemIngredient> accumulatedOutputs,
                                      List<ItemIngredient> baseInputs,
                                      List<ItemIngredient> baseOutputs,
                                      int parallel,
                                      double chanceMult,
                                      boolean voidItems) {
        List<ItemIngredient> testInputList = copyIngredientList(accumulatedInputs, baseInputs.size());
        for (ItemIngredient ing : baseInputs) {
            mergeItemIngredient(testInputList, ing.copyWithMultiplier(parallel));
        }
        ContentListMap testInputs = new ContentListMap();
        testInputs.put(ItemRecipeCapability.CAP, testInputList);
        if (!RecipeHelper.handleRecipe(physicalGroup, candidate, IO.IN, testInputs, true).isSuccess()) {
            return false;
        }

        if (voidItems) {
            return true;
        }

        List<ItemIngredient> testOutputList = copyIngredientList(accumulatedOutputs, baseOutputs.size());
        for (ItemIngredient scaledOut : scaleAndBoostOutputs(baseOutputs, parallel, chanceMult)) {
            mergeItemIngredient(testOutputList, scaledOut);
        }
        ContentListMap testOutputs = new ContentListMap();
        testOutputs.put(ItemRecipeCapability.CAP, testOutputList);
        return RecipeHelper.handleRecipe(physicalGroup, candidate, IO.OUT, testOutputs, true).isSuccess();
    }

    private ActionResult simulateCandidateFailure(RecipeHandlerGroup physicalGroup,
                                                  GTRecipe candidate,
                                                  List<ItemIngredient> accumulatedInputs,
                                                  List<ItemIngredient> accumulatedOutputs,
                                                  List<ItemIngredient> baseInputs,
                                                  List<ItemIngredient> baseOutputs,
                                                  double chanceMult,
                                                  boolean voidItems) {
        List<ItemIngredient> testInputList = copyIngredientList(accumulatedInputs, baseInputs.size());
        for (ItemIngredient ing : baseInputs) {
            mergeItemIngredient(testInputList, ing.copy());
        }
        ContentListMap testInputs = new ContentListMap();
        testInputs.put(ItemRecipeCapability.CAP, testInputList);
        ActionResult inResult = RecipeHelper.handleRecipe(physicalGroup, candidate, IO.IN, testInputs, true);
        if (!inResult.isSuccess() || voidItems) {
            return inResult;
        }

        List<ItemIngredient> testOutputList = copyIngredientList(accumulatedOutputs, baseOutputs.size());
        for (ItemIngredient scaledOut : scaleAndBoostOutputs(baseOutputs, 1, chanceMult)) {
            mergeItemIngredient(testOutputList, scaledOut);
        }
        ContentListMap testOutputs = new ContentListMap();
        testOutputs.put(ItemRecipeCapability.CAP, testOutputList);
        return RecipeHelper.handleRecipe(physicalGroup, candidate, IO.OUT, testOutputs, true);
    }

    private List<ItemIngredient> copyIngredientList(List<ItemIngredient> source, int extraCapacity) {
        List<ItemIngredient> copy = new ArrayList<>(source.size() + extraCapacity);
        for (ItemIngredient ingredient : source) {
            copy.add(ingredient.copy());
        }
        return copy;
    }

    private List<ItemIngredient> scaleAndBoostOutputs(List<ItemIngredient> baseOutputs, int parallel,
                                                      double chanceMult) {
        List<ItemIngredient> scaled = new ArrayList<>(baseOutputs.size());
        for (ItemIngredient out : baseOutputs) {
            ItemIngredient multiplied = out.copyWithMultiplier(parallel);
            if (multiplied instanceof ChancedItemIngredient chanced &&
                    chanced.getChance() > 0 &&
                    chanced.getChance() < IChancedIngredient.MAX_CHANCE) {
                int boosted = Mth.clamp((int) Math.round(chanced.getChance() * chanceMult), 1,
                        IChancedIngredient.MAX_CHANCE);
                multiplied = chanced.copyWithChance(boosted);
            }
            scaled.add(multiplied);
        }
        return scaled;
    }

    private void mergeItemIngredient(List<ItemIngredient> list, ItemIngredient incoming) {
        for (int i = 0; i < list.size(); i++) {
            ItemIngredient existing = list.get(i);
            if (existing instanceof SimpleItemIngredient a && incoming instanceof SimpleItemIngredient b &&
                    a.getItem() == b.getItem()) {
                int sum = (int) Math.min(Integer.MAX_VALUE, (long) a.getCount() + b.getCount());
                list.set(i, a.copyWithCount(sum));
                return;
            }
            if (existing instanceof SimpleTagIngredient a && incoming instanceof SimpleTagIngredient b &&
                    a.getTag().equals(b.getTag())) {
                int sum = (int) Math.min(Integer.MAX_VALUE, (long) a.getCount() + b.getCount());
                list.set(i, a.copyWithCount(sum));
                return;
            }
            if (existing instanceof ChancedItemIngredient a && incoming instanceof ChancedItemIngredient b &&
                    a.getChance() == b.getChance() && sameExactBase(a.getInner(), b.getInner())) {
                int totalMult = (int) Math.min(Integer.MAX_VALUE, (long) a.getMultiplier() + b.getMultiplier());
                list.set(i,
                        new ChancedItemIngredient(a.getInner().copy(), a.getChance()).copyWithMultiplier(totalMult));
                return;
            }
        }
        list.add(incoming);
    }

    private boolean sameExactBase(ItemIngredient a, ItemIngredient b) {
        if (a instanceof SimpleItemIngredient sa && b instanceof SimpleItemIngredient sb) {
            return sa.getItem() == sb.getItem() && sa.getCount() == sb.getCount();
        }
        if (a instanceof SimpleTagIngredient ta && b instanceof SimpleTagIngredient tb) {
            return ta.getTag().equals(tb.getTag()) && ta.getCount() == tb.getCount();
        }
        return false;
    }

    private static final class VirtualWaterHandler implements IRecipeHandler<FluidIngredient> {

        private final FluidStack waterStack;
        private final List<AbstractMapIngredient> mapIngredients;

        private VirtualWaterHandler(FluidStack waterStack) {
            this.waterStack = waterStack;
            List<AbstractMapIngredient> list = new ArrayList<>();
            list.addAll(FluidStackMapIngredient.from(waterStack));
            list.addAll(FluidTagMapIngredient.from(waterStack));
            this.mapIngredients = list;
        }

        @Override
        public IO getHandlerIO() {
            return IO.IN;
        }

        @Override
        public boolean handleRecipe(IO io, GTRecipe recipe, List<FluidIngredient> left, boolean simulate) {
            return false;
        }

        @Override
        public @NotNull List<Object> getContents() {
            return List.of(waterStack.copy());
        }

        @Override
        public @NotNull List<AbstractMapIngredient> getMapIngredients() {
            return mapIngredients;
        }

        @Override
        public double getTotalContentAmount() {
            return waterStack.getAmount();
        }

        @Override
        public RecipeCapability<FluidIngredient> getCapability() {
            return FluidRecipeCapability.CAP;
        }
    }

    private static final class VirtualCircuitHandler implements IRecipeHandler<ItemIngredient> {

        private final int configuration;
        private final List<AbstractMapIngredient> mapIngredients;

        private VirtualCircuitHandler(int configuration) {
            this.configuration = configuration;
            this.mapIngredients = CircuitMapIngredient.from(configuration);
        }

        @Override
        public IO getHandlerIO() {
            return IO.IN;
        }

        @Override
        public boolean handleRecipe(IO io, GTRecipe recipe, List<ItemIngredient> left, boolean simulate) {
            return false;
        }

        @Override
        public @NotNull List<Object> getContents() {
            return List.of(IntCircuitBehaviour.stack(configuration));
        }

        @Override
        public @NotNull List<AbstractMapIngredient> getMapIngredients() {
            return mapIngredients;
        }

        @Override
        public double getTotalContentAmount() {
            return 1;
        }

        @Override
        public boolean shouldSearchContent() {
            return false;
        }

        @Override
        public RecipeCapability<ItemIngredient> getCapability() {
            return ItemRecipeCapability.CAP;
        }
    }
}
