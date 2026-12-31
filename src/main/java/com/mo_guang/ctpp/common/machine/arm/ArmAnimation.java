package com.mo_guang.ctpp.common.machine.arm;

import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.mo_guang.ctpp.mixin.create.ArmAngleTargetAccessor;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmAngleTarget;

/** Client-side joint poses. Keep the last rendered stroke independent of the server's next transfer plan. */
public final class ArmAnimation {

    public record Frame(Pose pose, ItemStack item) {}

    public record Pose(float base, float lower, float upper, float head) {

        public static final Pose REST = new Pose(0, 135, 45, 0);

        public static Pose target(BlockPos origin, Vec3 point, Direction approach, boolean inverted) {
            return fromAngles(new ArmAngleTarget(origin, point, approach, inverted));
        }

        private static Pose target(ElectricArmMachine arm, CompoundTag tag, Pose fallback) {
            var point = ArmTarget.load(tag).resolve(arm.getLevel(), arm.getPos());
            if (point == null) return fallback.folded();
            return fromAngles(point.getTargetAngles(arm.getPos(), arm.getFrontFacing() == Direction.DOWN));
        }

        private static Pose fromAngles(ArmAngleTarget target) {
            var angles = (ArmAngleTargetAccessor) target;
            return new Pose(angles.ctpp$base(), angles.ctpp$lower(), angles.ctpp$upper(),
                    Mth.wrapDegrees(angles.ctpp$head()));
        }

        private Pose folded() {
            return new Pose(base, REST.lower, REST.upper, REST.head);
        }

        public Pose lerp(Pose to, float t) {
            return new Pose(AngleHelper.angleLerp(t, base, to.base), Mth.lerp(t, lower, to.lower),
                    Mth.lerp(t, upper, to.upper), AngleHelper.angleLerp(t, head, to.head));
        }

        // Like Create, fold the elbow during rotation, then reach out to the next point.
        private Pose reach(Pose to, float t) {
            Pose joints = t < .5f ? lerp(folded(), ease(2 * t)) : to.folded().lerp(to, ease(2 * t - 1));
            return new Pose(AngleHelper.angleLerp(ease(t), base, to.base), joints.lower, joints.upper, joints.head);
        }
    }

    private Pose previous = Pose.REST, current = Pose.REST, origin, pickup, delivery;
    private ItemStack sample = ItemStack.EMPTY;
    private long cycle = Long.MIN_VALUE;
    private float progress, previousProgress;
    private int idleTicks;
    private static final int RETRACT_TICKS = 5;

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    public Pose pose(float partialTick) {
        // Sample the path between ticks so even short, odd-length cycles reach the pickup at 50%.
        if (previousProgress != progress) return stroke(Mth.lerp(partialTick, previousProgress, progress));
        return previous.lerp(current, partialTick);
    }

    private Pose stroke(float t) {
        return t < .5f ? origin.reach(pickup, 2 * t) : pickup.reach(delivery, 2 * t - 1);
    }

    public ItemStack item(float partialTick) {
        float t = Mth.lerp(partialTick, previousProgress, progress);
        return t >= .5f && t < 1 ? sample : ItemStack.EMPTY;
    }

    void tick(ElectricArmMachine arm) {
        var transfer = arm.transfer;
        var motion = transfer.motion();
        previous = current;
        previousProgress = progress;
        if (!motion.contains("Cycle")) return;
        if (cycle != motion.getLong("Cycle")) {
            cycle = motion.getLong("Cycle");
            origin = current;
            pickup = Pose.target(arm, motion.getCompound("From"), origin);
            delivery = Pose.target(arm, motion.getCompound("To"), pickup);
            sample = ItemStack.of(motion.getCompound("Item"));
            progress = previousProgress = 0;
            idleTicks = 0;
        }

        int elapsed = transfer.progress();
        int duration = transfer.duration();
        if (!transfer.running()) {
            // Power loss and redstone pause mid-stroke. Only retract on completion or cancellation.
            if (elapsed > 0 && elapsed < duration) return;
            sample = ItemStack.EMPTY;
            if (idleTicks == 0) origin = current;
            if (idleTicks < RETRACT_TICKS)
                current = origin.lerp(origin.folded(), ease(++idleTicks / (float) RETRACT_TICKS));
            return;
        }
        // Absorb uneven packet arrival without replaying part of a stroke or skipping several ticks at once.
        float tick = progress * duration;
        float step = Mth.clamp(1 + .25f * (elapsed - tick - 1), .75f, 1.25f);
        progress = Math.min(Math.min(duration, elapsed + 1), tick + step) / duration;
        current = stroke(progress);
    }
}
