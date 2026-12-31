package com.mo_guang.ctpp.event;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.common.machine.arm.ArmTerminal;

@Mod.EventBusSubscriber(modid = CTPP.MODID)
public final class ArmTerminalEvents {

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void clickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (ArmTerminal.click(event.getEntity(), event.getItemStack(), event.getPos(),
                event.getHitVec().getDirection())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void clickAir(PlayerInteractEvent.RightClickItem event) {
        if (ArmTerminal.click(event.getEntity(), event.getItemStack(), null, Direction.UP)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }
}
