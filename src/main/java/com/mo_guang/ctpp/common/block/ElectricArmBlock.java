package com.mo_guang.ctpp.common.block;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.simibubi.create.AllShapes;

public class ElectricArmBlock extends MetaMachineBlock {

    public ElectricArmBlock(Properties properties, MachineDefinition definition) {
        super(properties, definition);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(RotationState.Y_AXIS.property,
                context.getClickedFace() == Direction.DOWN ? Direction.DOWN : Direction.UP);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(RotationState.Y_AXIS.property) == Direction.DOWN ?
                AllShapes.MECHANICAL_ARM_CEILING : AllShapes.MECHANICAL_ARM;
    }
}
