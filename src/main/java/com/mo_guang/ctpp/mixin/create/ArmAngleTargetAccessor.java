package com.mo_guang.ctpp.mixin.create;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmAngleTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ArmAngleTarget.class, remap = false)
public interface ArmAngleTargetAccessor {

    @Accessor("baseAngle")
    float ctpp$base();

    @Accessor("lowerArmAngle")
    float ctpp$lower();

    @Accessor("upperArmAngle")
    float ctpp$upper();

    @Accessor("headAngle")
    float ctpp$head();
}
