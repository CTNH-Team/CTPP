package com.mo_guang.ctpp.common.machine.arm;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public final class ElectricArmMachine extends TieredEnergyMachine implements IInteractedMachine {

    public final ArmTransfer transfer;
    public final ArmAnimation animation = new ArmAnimation();

    @Override
    @OnlyIn(Dist.CLIENT)
    public void clientTick() {
        super.clientTick();
        animation.tick(this);
    }

    @Override
    public InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                   BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) ArmTerminal.openList(serverPlayer, this);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static int range(int tier) {
        return 3 + tier;
    }

    public static int capacity(int tier) {
        if (tier <= GTValues.HV) return 64 + 32 * (tier - GTValues.LV);
        if (tier == GTValues.EV) return 256;
        // Add one stack per tier after IV, reaching GT's 1024-item limit at OpV.
        return 512 + 64 * (tier - GTValues.IV);
    }

    public static int cycleTicks(int tier) {
        // Leave at least one tick for each fold/reach phase of the pickup and delivery.
        if (tier <= GTValues.IV) return 20 - 2 * (tier - GTValues.LV);
        return Math.max(4, 12 - (tier - GTValues.IV));
    }

    public static int slots(int tier) {
        return 2 * tier;
    }

    public boolean inRange(BlockPos offset) {
        if (offset.equals(BlockPos.ZERO)) return false;
        int radius = range(tier);
        return offset.distSqr(BlockPos.ZERO) <= radius * radius;
    }

    public ElectricArmMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
        transfer = attachTrait(new ArmTransfer(this));
    }
}
