package com.mo_guang.ctpp.common.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IVoidable;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;
import java.util.Locale;

public class OreWashingPoolMachine extends KineticWorkableMultiblockMachine {

    public static final int MAX_WATER_CAPACITY = 16_000;
    public static final int WATER_PER_PARALLEL = 1_000;
    public static final int MAX_PARALLELS = MAX_WATER_CAPACITY / WATER_PER_PARALLEL;
    public static final int MAX_CLEANLINESS = 10_000; // 100.00%
    public static final int TRANSFER_RATE_PER_TICK = 1_000;
    public static final float MIN_RPM = 16.0f;
    private static final float REQUIRED_TORQUE = 128.0f;

    @CN("无")
    @EN("Empty")
    static Lang waterTypeNone;

    @CN("水")
    @EN("Water")
    static Lang waterTypeWater;

    @CN("蒸馏水")
    @EN("Distilled Water")
    static Lang waterTypeDistilled;

    @CN("水池水量：%s (%s / %s mB)")
    @EN("Pool Water: %s (%s / %s mB)")
    static Lang waterInfo;

    @CN("水质洁净度：%s%%")
    @EN("Cleanliness: %s%%")
    static Lang cleanlinessInfo;

    @CN("最大跨并行：%s / %s")
    @EN("Max Cross-Parallel: %s / %s")
    static Lang maxParallelInfo;

    @CN("转速 / 固定耗时：%s RPM / %s s (%s tick)")
    @EN("RPM / Fixed Cycle: %s RPM / %s s (%s ticks)")
    static Lang rpmAndDurationInfo;

    @CN("所需应力：%s su")
    @EN("Required Stress: %s su")
    static Lang requiredStressInfo;

    @CN("副产概率倍率：%sx")
    @EN("Byproduct Chance Multiplier: %sx")
    static Lang byproductChanceInfo;

    @CN("水池正在进/排水（暂停洗矿）")
    @EN("Transferring water/sewage (washing paused)")
    static Lang transferringFluidInfo;

    @CN("转速不足：需要至少 %s RPM")
    @EN("Insufficient RPM: requires at least %s RPM")
    static Lang insufficientRpm;

    @CN("输入应力不足：需要至少 %s su")
    @EN("Insufficient stress: requires at least %s su")
    static Lang insufficientStress;

    @CN("水池水量不足：至少需要 %s mB")
    @EN("Insufficient pool water: requires at least %s mB")
    static Lang insufficientWater;

    public OreWashingPoolMachine(IMachineBlockEntity holder) {
        super(holder);
        attachPersistentTrait("washing_pool", new WashingPoolTrait(this));
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new OreWashingPoolRecipeLogic(this);
    }

    @Override
    public List<RecipeHandlerGroup> getRecipeHandlerGroups() {
        var groups = super.getRecipeHandlerGroups();
        var pool = getTraitOrThrow(WashingPoolTrait.class);
        // Distinct buses exclude shared fluid hatches, but all buses wash in the same pool.
        for (var group : groups) {
            var fluids = group.getInputHandlerMap().get(FluidRecipeCapability.CAP);
            if (fluids == null || !fluids.contains(pool)) group.addHandlers(List.of(pool));
        }
        return groups;
    }

    @Override
    public boolean keepSubscribing() {
        return true;
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        onChanged();
    }

    float requiredStress() {
        return REQUIRED_TORQUE * Math.max(MIN_RPM, Math.abs(speed));
    }

    int cycleTicks(WashingPoolTrait pool) {
        double base = pool.distilled() ? 100 : 200;
        return Math.max(10,
                (int) Math.ceil(base * 64 / (Math.max(MIN_RPM, Math.abs(speed)) * (0.25 + 0.75 * pool.purity()))));
    }

    static String decimal(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel left, ConfiguratorPanel right) {
        super.attachConfigurators(left, right);
        IVoidable.attachConfigurators(left, this);
    }

    @Override
    public void addDisplayText(List<Component> text) {
        super.addDisplayText(text);
        if (!isFormed()) return;
        var pool = getTraitOrThrow(WashingPoolTrait.class);
        pool.describe(text::add);
        int ticks = cycleTicks(pool);
        text.add(rpmAndDurationInfo.translate(decimal(Math.abs(speed)), decimal(ticks / 20.0), ticks));
        text.add(requiredStressInfo.translate(FormattingUtil.formatNumbers(requiredStress())));
    }
}
