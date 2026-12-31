package com.mo_guang.ctpp.client.renderer;

import com.gregtechceu.gtceu.api.GTValues;

import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.common.blockentity.ElectricArmBlockEntity;
import com.mo_guang.ctpp.common.data.model.CTPPMachineModels;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class ElectricArmRenderer implements BlockEntityRenderer<BlockEntity> {

    private static final Map<Integer, Map<String, PartialModel>> MODELS = new HashMap<>();

    public static void init() {
        for (int tier : GTValues.tiersBetween(GTValues.LV, GTValues.OpV)) {
            String path = "block/electric_arm/" + GTValues.VN[tier].toLowerCase(Locale.ROOT) + "/";
            Map<String, PartialModel> models = new HashMap<>();
            for (String part : CTPPMachineModels.ARM_PARTS) models.put(part, PartialModel.of(CTPP.id(path + part)));
            MODELS.put(tier, models);
        }
    }

    @Override
    public void render(BlockEntity entity, float pt, PoseStack pose, MultiBufferSource buffers, int light,
                       int overlay) {
        if (!(entity instanceof ElectricArmBlockEntity be)) return;
        var arm = (ElectricArmMachine) be.getMetaMachine();
        boolean inverted = arm.getFrontFacing() == Direction.DOWN;
        var models = MODELS.get(arm.getTier());
        var controller = arm.transfer.controller();
        var frame = controller == null ? null : controller.armFrame(arm, pt);
        var angles = frame == null ? arm.animation.pose(pt) : frame.pose();
        ItemStack item = frame == null ? arm.animation.item(pt) : frame.item();
        var local = new PoseStack();
        var transform = TransformStack.of(local);
        var builder = buffers.getBuffer(RenderType.solid());
        Consumer<String> draw = part -> CachedBuffers.partial(models.get(part), be.getBlockState()).light(light)
                .transform(local).renderInto(pose, builder);
        transform.center();
        if (inverted) transform.rotateXDegrees(180);
        ArmRenderer.transformBase(transform, angles.base());
        draw.accept("base");
        ArmRenderer.transformLowerArm(transform, angles.lower() - 135);
        draw.accept("lower_body");
        ArmRenderer.transformUpperArm(transform, angles.upper() - 90);
        draw.accept("upper_body");
        ArmRenderer.transformHead(transform, angles.head());
        draw.accept("claw_base");
        var renderer = Minecraft.getInstance().getItemRenderer();
        var model = item.isEmpty() ? null : renderer.getModel(item, be.getLevel(), null, 0);
        boolean block = item.getItem() instanceof BlockItem && model != null && model.isGui3d();
        for (int sign : new int[] { 1, -1 }) {
            local.pushPose();
            ArmRenderer.transformClawHalf(transform, !item.isEmpty(), block, sign);
            draw.accept(sign > 0 ? "lower_claw_grip" : "upper_claw_grip");
            local.popPose();
        }
        if (model != null) {
            transform.rotateXDegrees(90);
            local.translate(0, block ? -9 / 16f : -10 / 16f, 0);
            float scale = block ? .5f : .625f;
            local.scale(scale, scale, scale);
            pose.pushPose();
            pose.last().pose().mul(local.last().pose());
            pose.last().normal().mul(local.last().normal());
            renderer.render(item, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
            pose.popPose();
        }
    }
}
