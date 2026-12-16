package com.mo_guang.ctpp.client.render;

import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderType;
import com.gregtechceu.gtceu.client.util.RenderUtil;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import com.mo_guang.ctpp.common.machine.multiblock.OreWashingPoolMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import org.jetbrains.annotations.Nullable;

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
    private static final int CAVITY_HALF_WIDTH = 2;
    private static final int CAVITY_MIN_DEPTH = 1;
    private static final int CAVITY_MAX_DEPTH = 5;
    private static final int POOL_HALF_WIDTH = 3;
    private static final int POOL_MAX_DEPTH = 6;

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
        Fluid displayFluid = machine.getDisplayFluid();
        return machine.isFormed() &&
                machine.getWaterAmount() > 0 &&
                displayFluid != null &&
                displayFluid != Fluids.EMPTY &&
                super.shouldRender(machine, cameraPos);
    }

    @Override
    public boolean shouldRenderOffScreen(OreWashingPoolMachine machine) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(OreWashingPoolMachine machine) {
        Direction front = machine.getFrontFacing();
        if (front.getAxis() == Direction.Axis.Y) {
            return super.getRenderBoundingBox(machine).inflate(POOL_MAX_DEPTH);
        }
        Direction back = front.getOpposite();
        Direction left = RelativeDirection.LEFT.getRelative(front, machine.getUpwardsFacing(), machine.isFlipped());
        Direction right = RelativeDirection.RIGHT.getRelative(front, machine.getUpwardsFacing(), machine.isFlipped());

        BlockPos pos = machine.getPos();
        BlockPos cornerA = pos.relative(right, POOL_HALF_WIDTH).below(1);
        BlockPos cornerB = pos.relative(back, POOL_MAX_DEPTH).relative(left, POOL_HALF_WIDTH).above(1);

        int minX = Math.min(cornerA.getX(), cornerB.getX());
        int minY = Math.min(cornerA.getY(), cornerB.getY());
        int minZ = Math.min(cornerA.getZ(), cornerB.getZ());
        int maxX = Math.max(cornerA.getX(), cornerB.getX()) + 1;
        int maxY = Math.max(cornerA.getY(), cornerB.getY()) + 1;
        int maxZ = Math.max(cornerA.getZ(), cornerB.getZ()) + 1;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(OreWashingPoolMachine machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!ConfigHolder.INSTANCE.client.renderer.renderFluids) {
            return;
        }
        if (!machine.isFormed() || machine.getWaterAmount() <= 0) {
            return;
        }
        Fluid displayFluid = machine.getDisplayFluid();
        if (displayFluid == null || displayFluid == Fluids.EMPTY) {
            return;
        }

        Direction front = machine.getFrontFacing();
        if (front.getAxis() == Direction.Axis.Y) {
            return;
        }
        Direction back = front.getOpposite();
        Direction left = RelativeDirection.LEFT.getRelative(front, machine.getUpwardsFacing(), machine.isFlipped());
        Direction right = RelativeDirection.RIGHT.getRelative(front, machine.getUpwardsFacing(), machine.isFlipped());

        // Compute interior 5x5 horizontal block range in controller-local coordinates
        BlockPos cornerA = BlockPos.ZERO.relative(back, CAVITY_MIN_DEPTH).relative(right, CAVITY_HALF_WIDTH);
        BlockPos cornerB = BlockPos.ZERO.relative(back, CAVITY_MAX_DEPTH).relative(left, CAVITY_HALF_WIDTH);
        int minBx = Math.min(cornerA.getX(), cornerB.getX());
        int maxBx = Math.max(cornerA.getX(), cornerB.getX());
        int minBz = Math.min(cornerA.getZ(), cornerB.getZ());
        int maxBz = Math.max(cornerA.getZ(), cornerB.getZ());

        float fillRatio = Mth.clamp(machine.getWaterFillRatio(), 0.0f, 1.0f);
        float fillHeight = Math.max(MIN_FILL_HEIGHT, MAX_FILL_HEIGHT * fillRatio);

        IClientFluidTypeExtensions fluidExtensions = IClientFluidTypeExtensions.of(displayFluid);
        TextureAtlasSprite sprite = RenderUtil.FluidTextureType.STILL.map(fluidExtensions);
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        int color = machine.getInterpolatedFluidColor();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = FLUID_ALPHA;

        VertexConsumer consumer = buffer.getBuffer(Sheets.translucentCullBlockSheet());
        PoseStack.Pose pose = poseStack.last();
        Level level = machine.getLevel();
        BlockPos controllerPos = machine.getPos();

        // Top surface (tiled per block across the 5x5 interior)
        int topCellY = fillHeight > 1.0f ? 1 : 0;
        for (int bx = minBx; bx <= maxBx; bx++) {
            float x0 = (bx == minBx) ? (bx + WALL_INSET) : bx;
            float x1 = (bx == maxBx) ? (bx + 1.0f - WALL_INSET) : (bx + 1.0f);
            for (int bz = minBz; bz <= maxBz; bz++) {
                float z0 = (bz == minBz) ? (bz + WALL_INSET) : bz;
                float z1 = (bz == maxBz) ? (bz + 1.0f - WALL_INSET) : (bz + 1.0f);
                int light = getCellLight(level, controllerPos, bx, topCellY, bz, packedLight);
                emitQuad(consumer, pose,
                        x0, fillHeight, z0, u0, v0,
                        x0, fillHeight, z1, u0, v1,
                        x1, fillHeight, z1, u1, v1,
                        x1, fillHeight, z0, u1, v0,
                        r, g, b, a, packedOverlay, light,
                        0.0f, 1.0f, 0.0f);
            }
        }

        // Four side walls (tiled per block horizontally and split by vertical layer to prevent UV stretching)
        int maxLayer = fillHeight > 1.0f ? 1 : 0;
        for (int by = 0; by <= maxLayer; by++) {
            float y0 = (by == 0) ? WALL_INSET : 1.0f;
            float y1 = (by == 0) ? Math.min(1.0f, fillHeight) : fillHeight;
            if (y1 <= y0) {
                continue;
            }
            float vEnd = Mth.lerp(y1 - y0, v0, v1);

            // NORTH side (-Z)
            float northZ = minBz + WALL_INSET;
            for (int bx = minBx; bx <= maxBx; bx++) {
                float x0 = (bx == minBx) ? (bx + WALL_INSET) : bx;
                float x1 = (bx == maxBx) ? (bx + 1.0f - WALL_INSET) : (bx + 1.0f);
                int light = getCellLight(level, controllerPos, bx, by, minBz, packedLight);
                emitQuad(consumer, pose,
                        x0, y0, northZ, u1, vEnd,
                        x0, y1, northZ, u1, v0,
                        x1, y1, northZ, u0, v0,
                        x1, y0, northZ, u0, vEnd,
                        r, g, b, a, packedOverlay, light,
                        0.0f, 0.0f, -1.0f);
            }

            // SOUTH side (+Z)
            float southZ = maxBz + 1.0f - WALL_INSET;
            for (int bx = minBx; bx <= maxBx; bx++) {
                float x0 = (bx == minBx) ? (bx + WALL_INSET) : bx;
                float x1 = (bx == maxBx) ? (bx + 1.0f - WALL_INSET) : (bx + 1.0f);
                int light = getCellLight(level, controllerPos, bx, by, maxBz, packedLight);
                emitQuad(consumer, pose,
                        x0, y0, southZ, u0, vEnd,
                        x1, y0, southZ, u1, vEnd,
                        x1, y1, southZ, u1, v0,
                        x0, y1, southZ, u0, v0,
                        r, g, b, a, packedOverlay, light,
                        0.0f, 0.0f, 1.0f);
            }

            // WEST side (-X)
            float westX = minBx + WALL_INSET;
            for (int bz = minBz; bz <= maxBz; bz++) {
                float z0 = (bz == minBz) ? (bz + WALL_INSET) : bz;
                float z1 = (bz == maxBz) ? (bz + 1.0f - WALL_INSET) : (bz + 1.0f);
                int light = getCellLight(level, controllerPos, minBx, by, bz, packedLight);
                emitQuad(consumer, pose,
                        westX, y0, z0, u0, vEnd,
                        westX, y0, z1, u1, vEnd,
                        westX, y1, z1, u1, v0,
                        westX, y1, z0, u0, v0,
                        r, g, b, a, packedOverlay, light,
                        -1.0f, 0.0f, 0.0f);
            }

            // EAST side (+X)
            float eastX = maxBx + 1.0f - WALL_INSET;
            for (int bz = minBz; bz <= maxBz; bz++) {
                float z0 = (bz == minBz) ? (bz + WALL_INSET) : bz;
                float z1 = (bz == maxBz) ? (bz + 1.0f - WALL_INSET) : (bz + 1.0f);
                int light = getCellLight(level, controllerPos, maxBx, by, bz, packedLight);
                emitQuad(consumer, pose,
                        eastX, y0, z0, u1, vEnd,
                        eastX, y1, z0, u1, v0,
                        eastX, y1, z1, u0, v0,
                        eastX, y0, z1, u0, vEnd,
                        r, g, b, a, packedOverlay, light,
                        1.0f, 0.0f, 0.0f);
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static int getCellLight(@Nullable Level level, BlockPos controllerPos, int rx, int ry, int rz,
                                    int fallbackLight) {
        if (level == null) {
            return fallbackLight;
        }
        return LevelRenderer.getLightColor(level, controllerPos.offset(rx, ry, rz));
    }

    @OnlyIn(Dist.CLIENT)
    private static void emitQuad(VertexConsumer consumer, PoseStack.Pose pose,
                                 float x1, float y1, float z1, float u1, float v1,
                                 float x2, float y2, float z2, float u2, float v2,
                                 float x3, float y3, float z3, float u3, float v3,
                                 float x4, float y4, float z4, float u4, float v4,
                                 int r, int g, int b, int a, int packedOverlay, int packedLight,
                                 float nx, float ny, float nz) {
        emitVertex(consumer, pose, x1, y1, z1, r, g, b, a, u1, v1, packedOverlay, packedLight, nx, ny, nz);
        emitVertex(consumer, pose, x2, y2, z2, r, g, b, a, u2, v2, packedOverlay, packedLight, nx, ny, nz);
        emitVertex(consumer, pose, x3, y3, z3, r, g, b, a, u3, v3, packedOverlay, packedLight, nx, ny, nz);
        emitVertex(consumer, pose, x4, y4, z4, r, g, b, a, u4, v4, packedOverlay, packedLight, nx, ny, nz);
    }

    @OnlyIn(Dist.CLIENT)
    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                   float x, float y, float z,
                                   int r, int g, int b, int a,
                                   float u, float v, int packedOverlay, int packedLight,
                                   float nx, float ny, float nz) {
        consumer.vertex(pose.pose(), x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }
}
