package com.mo_guang.ctpp.common.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IVoidable;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.mo_guang.ctpp.common.machine.multiblock.part.KineticPartMachine;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;
import java.util.Locale;

public class OreWashingPoolMachine extends KineticWorkableMultiblockMachine {

    public static final int MAX_WATER_CAPACITY = 16_000;
    public static final int WATER_PER_PARALLEL = 1_000;
    public static final int MAX_PARALLELS = 16;
    public static final int MAX_CLEANLINESS = 10_000; // 100.00%
    public static final int TRANSFER_RATE_PER_TICK = 1_000;
    public static final float MIN_RPM = 16.0f;
    public static final float REQUIRED_STRESS = 2048.0f; // 1x LV Kinetic Input Box at 16 RPM = 2048 SU

    private static final int SEWAGE_COLOR = 0x5C5336;
    private static final int CLEAN_WATER_COLOR = 0x3F76E4;
    private static final int CLEAN_DISTILLED_COLOR = 0x4A9CE8;

    public enum WaterType {
        NONE,
        WATER,
        DISTILLED_WATER
    }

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

    @Persisted
    @DescSynced
    private int waterAmount = 0;

    @Persisted
    @DescSynced
    private int waterTypeOrdinal = WaterType.NONE.ordinal();

    @Persisted
    @DescSynced
    private int cleanliness = 0;

    @DescSynced
    private boolean transferringFluid = false;

    public OreWashingPoolMachine(IMachineBlockEntity holder, Object... args) {
        super(holder);
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new OreWashingPoolRecipeLogic(this);
    }

    @Override
    public boolean keepSubscribing() {
        return true;
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        refreshKineticState();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        speed = 0;
        speedConsistent = false;
        transferringFluid = false;
    }

    @Override
    public void onPartUnload() {
        super.onPartUnload();
        speed = 0;
        speedConsistent = false;
        transferringFluid = false;
    }

    @Override
    public void onChanged() {
        super.onChanged();
        if (!speedConsistent && speed != 0) {
            speed = 0;
            updateRotateBlocks(false);
        }
    }

    public void refreshKineticState() {
        if (!isFormed()) {
            speed = 0;
            speedConsistent = false;
            return;
        }
        speedConsistent = checkInputSpeedConsistent();
        if (speedConsistent) {
            updateMachineSpeed();
        } else if (speed != 0) {
            speed = 0;
            updateRotateBlocks(false);
        }
    }

    @Override
    public void updateMachineSpeed() {
        float previousSpeed = speed;
        float nextSpeed = 0;
        for (IMultiPart part : getParts()) {
            if (part instanceof KineticPartMachine kineticPart && kineticPart.getIO() == IO.IN) {
                float partSpeed = kineticPart.getKineticHolder().getSpeed();
                if (Math.abs(partSpeed) >= 0.01F) {
                    nextSpeed = partSpeed;
                    break;
                }
            }
        }
        speed = nextSpeed;
        if (speed != previousSpeed) {
            updateRotateBlocks(getRecipeLogic().isWorking() && Math.abs(speed) >= 0.01F);
        }
    }

    public boolean isSpeedConsistent() {
        return speedConsistent;
    }

    @Override
    public @Nullable Component beforeWorking(@NotNull GTRecipe recipe) {
        refreshKineticState();
        if (!speedConsistent) {
            return sameSpeedRequired.translate();
        }
        if (Math.abs(speed) < MIN_RPM) {
            return insufficientRpm.translate(FormattingUtil.formatNumbers(MIN_RPM));
        }
        if (getTotalInputStress() < REQUIRED_STRESS) {
            return insufficientStress.translate(FormattingUtil.formatNumbers(REQUIRED_STRESS));
        }
        return super.beforeWorking(recipe);
    }

    @Override
    public boolean onWorking() {
        return speedConsistent &&
                Math.abs(speed) >= MIN_RPM &&
                getTotalInputStress() >= REQUIRED_STRESS &&
                super.onWorking();
    }

    public int getWaterAmount() {
        return Mth.clamp(waterAmount, 0, MAX_WATER_CAPACITY);
    }

    public float getWaterFillRatio() {
        return Mth.clamp((float) getWaterAmount() / MAX_WATER_CAPACITY, 0.0f, 1.0f);
    }

    public WaterType getWaterType() {
        if (waterAmount <= 0) {
            return WaterType.NONE;
        }
        WaterType[] values = WaterType.values();
        if (waterTypeOrdinal < 0 || waterTypeOrdinal >= values.length) {
            return WaterType.NONE;
        }
        return values[waterTypeOrdinal];
    }

    public int getCleanliness() {
        if (waterAmount <= 0) {
            return 0;
        }
        return Mth.clamp(cleanliness, 0, MAX_CLEANLINESS);
    }

    public float getCleanlinessRatio() {
        return (float) getCleanliness() / MAX_CLEANLINESS;
    }

    public Fluid getDisplayFluid() {
        return switch (getWaterType()) {
            case DISTILLED_WATER -> GTMaterials.DistilledWater.getFluid();
            case WATER -> GTMaterials.Water.getFluid();
            case NONE -> Fluids.EMPTY;
        };
    }

    public int getInterpolatedFluidColor() {
        float t = getCleanlinessRatio();
        int targetColor = getWaterType() == WaterType.DISTILLED_WATER ? CLEAN_DISTILLED_COLOR : CLEAN_WATER_COLOR;
        int r0 = (SEWAGE_COLOR >> 16) & 0xFF;
        int g0 = (SEWAGE_COLOR >> 8) & 0xFF;
        int b0 = SEWAGE_COLOR & 0xFF;
        int r1 = (targetColor >> 16) & 0xFF;
        int g1 = (targetColor >> 8) & 0xFF;
        int b1 = targetColor & 0xFF;
        int r = Mth.clamp(Math.round(Mth.lerp(t, r0, r1)), 0, 255);
        int g = Mth.clamp(Math.round(Mth.lerp(t, g0, g1)), 0, 255);
        int b = Mth.clamp(Math.round(Mth.lerp(t, b0, b1)), 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public int getMaxParallels() {
        int amount = getWaterAmount();
        return amount < WATER_PER_PARALLEL ? 0 : Math.min(MAX_PARALLELS, amount / WATER_PER_PARALLEL);
    }

    public int getFixedDuration() {
        double base = getWaterType() == WaterType.DISTILLED_WATER ? 100.0 : 200.0;
        double cleanFactor = 0.25 + 0.75 * getCleanlinessRatio();
        double rpmFactor = Math.max(MIN_RPM, getEffectiveSpeed()) / 64.0;
        return Math.max(10, (int) Math.ceil(base / (rpmFactor * cleanFactor)));
    }

    public double getByproductChanceMultiplier() {
        return 0.5 + 1.0 * getCleanlinessRatio() + (getWaterType() == WaterType.DISTILLED_WATER ? 0.25 : 0.0);
    }

    public float getRequiredStress() {
        return REQUIRED_STRESS;
    }

    public boolean isTransferringFluid() {
        return transferringFluid;
    }

    void setWaterState(int amount, WaterType type, int newCleanliness) {
        int clampedAmount = Mth.clamp(amount, 0, MAX_WATER_CAPACITY);
        if (clampedAmount <= 0 || type == WaterType.NONE) {
            this.waterAmount = 0;
            this.waterTypeOrdinal = WaterType.NONE.ordinal();
            this.cleanliness = 0;
        } else {
            this.waterAmount = clampedAmount;
            this.waterTypeOrdinal = type.ordinal();
            this.cleanliness = Mth.clamp(newCleanliness, 0, MAX_CLEANLINESS);
        }
        markDirty();
    }

    void setTransferringFluid(boolean transferring) {
        this.transferringFluid = transferring;
    }

    private float getEffectiveSpeed() {
        if (!isRemote() || speed != 0) {
            return Math.abs(speed);
        }
        for (IMultiPart part : getParts()) {
            if (part instanceof KineticPartMachine kineticPart && kineticPart.getIO() == IO.IN) {
                float partSpeed = Math.abs(kineticPart.getKineticHolder().getSpeed());
                if (partSpeed >= 0.01F) {
                    return partSpeed;
                }
            }
        }
        return 0.0f;
    }

    private Component getWaterTypeComponent() {
        return switch (getWaterType()) {
            case DISTILLED_WATER -> waterTypeDistilled.translate().withStyle(ChatFormatting.AQUA);
            case WATER -> waterTypeWater.translate().withStyle(ChatFormatting.BLUE);
            case NONE -> waterTypeNone.translate().withStyle(ChatFormatting.GRAY);
        };
    }

    private String formatCleanlinessPercent() {
        return String.format(Locale.ROOT, "%.2f", getCleanliness() / 100.0);
    }

    private ChatFormatting getCleanlinessColor() {
        int clean = getCleanliness();
        if (clean >= 8_000) {
            return ChatFormatting.GREEN;
        }
        if (clean >= 4_000) {
            return ChatFormatting.YELLOW;
        }
        return ChatFormatting.GOLD;
    }

    private String formatByproductMultiplier() {
        return String.format(Locale.ROOT, "%.2f", getByproductChanceMultiplier());
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel left, ConfiguratorPanel right) {
        super.attachConfigurators(left, right);
        IVoidable.attachConfigurators(left, this);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (!isFormed()) {
            return;
        }
        int fixedTicks = getFixedDuration();
        textList.add(waterInfo.translate(
                getWaterTypeComponent(),
                FormattingUtil.formatNumbers(getWaterAmount()),
                FormattingUtil.formatNumbers(MAX_WATER_CAPACITY)));
        textList.add(cleanlinessInfo.translate(formatCleanlinessPercent()).withStyle(getCleanlinessColor()));
        textList.add(maxParallelInfo.translate(getMaxParallels(), MAX_PARALLELS).withStyle(ChatFormatting.AQUA));
        textList.add(rpmAndDurationInfo.translate(
                String.format(Locale.ROOT, "%.1f", getEffectiveSpeed()),
                String.format(Locale.ROOT, "%.2f", fixedTicks / 20.0),
                fixedTicks));
        textList.add(requiredStressInfo.translate(FormattingUtil.formatNumbers(REQUIRED_STRESS)));
        textList.add(byproductChanceInfo.translate(formatByproductMultiplier()).withStyle(ChatFormatting.GOLD));
        if (isTransferringFluid()) {
            textList.add(transferringFluidInfo.translate().withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    protected void writeMachineJadeData(CompoundTag data, BlockAccessor accessor) {
        super.writeMachineJadeData(data, accessor);
    }

    @Override
    protected void appendMachineJadeTooltip(CompoundTag data, ITooltip tooltip, BlockAccessor accessor,
                                            IPluginConfig config) {
        super.appendMachineJadeTooltip(data, tooltip, accessor, config);
        if (!data.getBoolean("formed")) {
            return;
        }
        tooltip.add(waterInfo.translate(
                getWaterTypeComponent(),
                FormattingUtil.formatNumbers(getWaterAmount()),
                FormattingUtil.formatNumbers(MAX_WATER_CAPACITY)));
        tooltip.add(cleanlinessInfo.translate(formatCleanlinessPercent()).withStyle(getCleanlinessColor()));
        tooltip.add(maxParallelInfo.translate(getMaxParallels(), MAX_PARALLELS).withStyle(ChatFormatting.AQUA));
        tooltip.add(byproductChanceInfo.translate(formatByproductMultiplier()).withStyle(ChatFormatting.GOLD));
        if (isTransferringFluid()) {
            tooltip.add(transferringFluidInfo.translate().withStyle(ChatFormatting.YELLOW));
        }
    }
}
