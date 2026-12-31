package com.mo_guang.ctpp.common.blockentity;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import com.mo_guang.ctpp.common.machine.arm.ArmTerminal;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;

@Prefix("electric_arm")
public final class ElectricArmBlockEntity extends MetaMachineBlockEntity implements IHaveGoggleInformation {

    @CN("耗电：%s EU/t（%s · 1A）")
    @EN("Consumption: %s EU/t (%s · 1A)")
    private static Lang power;
    @CN("已绑定目标：%s / %s")
    @EN("Bound targets: %s / %s")
    private static Lang bound;

    public ElectricArmBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        var arm = (ElectricArmMachine) getMetaMachine();
        int tier = arm.getTier();
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(power.translate(FormattingUtil.formatNumbers(arm.transfer.running() ? GTValues.V[tier] : 0),
                GTValues.VNF[tier]).withStyle(ChatFormatting.AQUA));
        tooltip.add(ArmTerminal.throughput(tier).withStyle(ChatFormatting.GRAY));
        tooltip.add(
                bound.translate(arm.transfer.size(), ElectricArmMachine.slots(tier)).withStyle(ChatFormatting.GRAY));
        return true;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3);
    }
}
