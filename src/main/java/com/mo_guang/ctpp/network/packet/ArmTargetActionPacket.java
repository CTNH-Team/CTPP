package com.mo_guang.ctpp.network.packet;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.cover.data.TransferMode;
import com.gregtechceu.gtceu.common.network.GTNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import com.mo_guang.ctpp.common.machine.arm.ArmTerminal;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record ArmTargetActionPacket(List<Change> changes, @Nullable BlockPos locateOffset)
        implements GTNetwork.INetPacket {

    public record Change(BlockPos offset, IO io, TransferMode mode, int amount, int filterSlot, boolean remove) {

        public static final int KEEP = -1, CLEAR = -2;

        private Change(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readEnum(IO.class), buf.readEnum(TransferMode.class), buf.readVarInt(),
                    buf.readByte(), buf.readBoolean());
        }
    }

    public static ArmTargetActionPacket save(List<Change> changes) {
        return new ArmTargetActionPacket(changes, null);
    }

    public static ArmTargetActionPacket locate(BlockPos offset) {
        return new ArmTargetActionPacket(List.of(), offset);
    }

    public static ArmTargetActionPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        // A save always has at least one change. Zero denotes a read-only lookup by offset.
        if (count == 0 && buf.readableBytes() == Long.BYTES) return locate(buf.readBlockPos());
        if (count < 1 || count > ElectricArmMachine.slots(GTValues.OpV)) return save(List.of());
        var result = new ArrayList<Change>(count);
        for (int i = 0; i < count; i++) result.add(new Change(buf));
        return save(result);
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        if (locateOffset != null) {
            buf.writeVarInt(0);
            buf.writeBlockPos(locateOffset);
            return;
        }
        buf.writeCollection(changes, (b, c) -> {
            b.writeBlockPos(c.offset());
            b.writeEnum(c.io());
            b.writeEnum(c.mode());
            b.writeVarInt(c.amount());
            b.writeByte(c.filterSlot());
            b.writeBoolean(c.remove());
        });
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        var player = context.getSender();
        if (player == null) return;
        if (locateOffset != null) ArmTerminal.locate(player, locateOffset);
        else ArmTerminal.apply(player, changes);
    }
}
