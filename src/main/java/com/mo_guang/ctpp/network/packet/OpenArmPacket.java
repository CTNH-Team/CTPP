package com.mo_guang.ctpp.network.packet;

import com.gregtechceu.gtceu.common.network.GTNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import com.mo_guang.ctpp.client.ElectricArmScreen;
import com.mo_guang.ctpp.common.machine.arm.ArmTarget;

import java.util.List;

public record OpenArmPacket(BlockPos arm, int tier, List<ArmTarget> targets, List<ArmTarget> editing)
        implements GTNetwork.INetPacket {

    public OpenArmPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readList(ArmTarget::new), buf.readList(ArmTarget::new));
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(arm);
        buf.writeVarInt(tier);
        buf.writeCollection(targets, (b, t) -> t.write(b));
        buf.writeCollection(editing, (b, t) -> t.write(b));
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ElectricArmScreen.open(this));
    }
}
