package com.mo_guang.ctpp.client.render;

import com.gregtechceu.gtceu.client.renderer.block.FluidBlockRenderer;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderType;
import com.gregtechceu.gtceu.client.util.RenderUtil;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import com.mo_guang.ctpp.common.machine.multiblock.OreWashingPoolMachine;
import com.mo_guang.ctpp.common.machine.multiblock.WashingPoolTrait;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import org.joml.Vector3f;

public class OreWashingPoolFluidRender extends DynamicRender<OreWashingPoolMachine, OreWashingPoolFluidRender> {

    // spotless:off
    public static final Codec<OreWashingPoolFluidRender> CODEC = Codec.unit(OreWashingPoolFluidRender::new);
    public static final DynamicRenderType<OreWashingPoolMachine, OreWashingPoolFluidRender> TYPE = new DynamicRenderType<>(CODEC);
    // spotless:on

    private static final float MIN_FILL_HEIGHT = 0.05f;
    private static final float MAX_FILL_HEIGHT = 1.85f;
    private static final float WALL_INSET = 0.002f;
    private static final int FLUID_ALPHA = 220;

    // 7x3x7 pool with 5x2x5 interior cavity (controller centered on front wall at y=1)
    private static final int RADIUS = 2;
    private static final FluidBlockRenderer FLUID = FluidBlockRenderer.Builder.create().getRenderer();

    public OreWashingPoolFluidRender() {}

    @Override
    public DynamicRenderType<OreWashingPoolMachine, OreWashingPoolFluidRender> getType() {
        return TYPE;
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    @Override
    public boolean shouldRender(OreWashingPoolMachine machine, Vec3 cameraPos) {
        if (!ConfigHolder.INSTANCE.client.renderer.renderFluids) {
            return false;
        }
        return machine.isFormed() &&
                !machine.getTraitOrThrow(WashingPoolTrait.class).getWater().isEmpty() &&
                super.shouldRender(machine, cameraPos);
    }

    @Override
    public boolean shouldRenderOffScreen(OreWashingPoolMachine machine) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(OreWashingPoolMachine machine) {
        var center = machine.getPos().relative(machine.getFrontFacing().getOpposite(), RADIUS + 1);
        return new AABB(center).inflate(RADIUS + 1, 1, RADIUS + 1);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(OreWashingPoolMachine machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        var pool = machine.getTraitOrThrow(WashingPoolTrait.class);
        if (!machine.isFormed() || pool.getWater().isEmpty() || !ConfigHolder.INSTANCE.client.renderer.renderFluids)
            return;
        var center = BlockPos.ZERO.relative(machine.getFrontFacing().getOpposite(), RADIUS + 1);
        float ratio = (float) pool.getWater().getAmount() / OreWashingPoolMachine.MAX_WATER_CAPACITY;
        float height = Math.max(MIN_FILL_HEIGHT, MAX_FILL_HEIGHT * ratio);
        var sprite = RenderUtil.FluidTextureType.STILL.map(IClientFluidTypeExtensions.of(pool.getWater().getFluid()));
        int color = FastColor.ARGB32.lerp(pool.purity(), 0x5C5336, pool.distilled() ? 0x4A9CE8 : 0x3F76E4);
        var consumer = buffer.getBuffer(Sheets.translucentCullBlockSheet());
        for (int y = 0; y < height; y++) {
            float layer = Math.min(1, height - y);
            for (var face : Direction.values()) {
                boolean top = face == Direction.UP;
                if (face == Direction.DOWN || (top && y + 1 < height)) continue;
                // GT labels horizontal vertices by the view direction, opposite the outward normal.
                var vertices = RenderUtil.getVertices(top ? face : face.getOpposite());
                var quad = new Vector3f[4];
                for (int i = 0; i < quad.length; i++) {
                    quad[i] = new Vector3f(vertices[i]).mul(1, layer, 1);
                    if (!top) quad[i].fma(-WALL_INSET, face.step());
                }
                var normal = face.step();
                float vEnd = top ? sprite.getV1() : Mth.lerp(layer, sprite.getV0(), sprite.getV1());
                int dx = face.getStepX() * RADIUS;
                int dz = face.getStepZ() * RADIUS;
                for (int x = dx == 0 ? -RADIUS : dx; x <= (dx == 0 ? RADIUS : dx); x++) {
                    for (int z = dz == 0 ? -RADIUS : dz; z <= (dz == 0 ? RADIUS : dz); z++) {
                        var pos = center.offset(x, y, z);
                        int light = machine.getLevel() == null ? packedLight :
                                LevelRenderer.getLightColor(machine.getLevel(), machine.getPos().offset(pos));
                        poseStack.pushPose();
                        poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
                        FLUID.drawFace(poseStack.last().pose(), consumer, quad, normal, sprite.getU0(), sprite.getU1(),
                                top ? sprite.getV0() : vEnd, top ? vEnd : sprite.getV0(), FastColor.ARGB32.red(color),
                                FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color), FLUID_ALPHA, packedOverlay,
                                light);
                        poseStack.popPose();
                    }
                }
            }
        }
    }
}
