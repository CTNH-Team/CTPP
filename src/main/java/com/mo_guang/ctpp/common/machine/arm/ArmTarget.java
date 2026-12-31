package com.mo_guang.ctpp.common.machine.arm;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.cover.data.TransferMode;
import com.gregtechceu.gtceu.common.pipelike.item.ItemNetHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import com.mo_guang.ctpp.common.block.ElectricArmBlock;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import org.jetbrains.annotations.Nullable;

// Offsets keep a saved route local to its machine, including after a structure move.
public record ArmTarget(BlockPos offset, Direction face, IO io, TransferMode mode, int amount, ArmFilter filter) {

    public static final int MAX_AMOUNT = TransferMode.TRANSFER_EXACT.maxStackSize;

    public ArmTarget(BlockPos offset, Direction face, IO io, TransferMode mode, int amount) {
        this(offset, face, io, mode, amount, ArmFilter.EMPTY);
    }

    @Nullable
    public ArmInteractionPoint resolve(Level level, BlockPos arm) {
        BlockPos pos = arm.offset(offset);
        if (!level.hasChunkAt(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ElectricArmBlock) return null;
        // Create points have custom behaviour (belts, funnels, deployers...). Preserve it.
        if (!(state.getBlock() instanceof MetaMachineBlock)) {
            var point = ArmInteractionPoint.create(level, pos, state);
            if (point != null) return point;
        }
        var handler = inventory(level, arm);
        if (handler == null) return null;
        return new ArmInteractionPoint(INVENTORY, level, pos, state) {

            @Override
            protected IItemHandler getHandler() {
                return handler;
            }
        };
    }

    public boolean valid(Level level, BlockPos arm) {
        var point = resolve(level, arm);
        return point != null && (io == IO.OUT || io == IO.IN && !(point instanceof DepositOnlyArmInteractionPoint)) &&
                amount > 0 && amount <= MAX_AMOUNT;
    }

    public static boolean canReadStock(@Nullable IItemHandler handler) {
        return handler != null && !(handler instanceof ItemNetHandler);
    }

    @Nullable
    public IItemHandler inventory(Level level, BlockPos arm) {
        var be = level.getBlockEntity(arm.offset(offset));
        if (be == null) return null;
        Direction side = be.getBlockState().getBlock() instanceof MetaMachineBlock ||
                !ArmInteractionPoint.isInteractable(level, be.getBlockPos(), be.getBlockState()) ? face : Direction.UP;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
    }

    // Only used by this arm. Do not add a catch-all inventory type to Create's global registry.
    private static final ArmInteractionPointType INVENTORY = new ArmInteractionPointType() {

        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return level.getBlockEntity(pos) != null;
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new ArmInteractionPoint(this, level, pos, state);
        }
    };

    public CompoundTag save() {
        var tag = location();
        if (!filter.sample().isEmpty()) tag.put("Filter", filter.sample().save(new CompoundTag()));
        return tag;
    }

    public CompoundTag location() {
        var tag = new CompoundTag();
        tag.putLong("Offset", offset.asLong());
        tag.putString("Face", face.name());
        tag.putString("IO", io.name());
        tag.putString("Mode", mode.name());
        tag.putInt("Amount", amount);
        return tag;
    }

    public static ArmTarget load(CompoundTag tag) {
        return new ArmTarget(BlockPos.of(tag.getLong("Offset")), Direction.valueOf(tag.getString("Face")),
                IO.valueOf(tag.getString("IO")), TransferMode.valueOf(tag.getString("Mode")), tag.getInt("Amount"),
                tag.contains("Filter") ? new ArmFilter(ItemStack.of(tag.getCompound("Filter"))) : ArmFilter.EMPTY);
    }

    public ArmTarget(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readEnum(Direction.class), buf.readEnum(IO.class),
                buf.readEnum(TransferMode.class), buf.readVarInt(), new ArmFilter(buf.readItem()));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(offset);
        buf.writeEnum(face);
        buf.writeEnum(io);
        buf.writeEnum(mode);
        buf.writeVarInt(amount);
        buf.writeItem(filter.sample());
    }
}
