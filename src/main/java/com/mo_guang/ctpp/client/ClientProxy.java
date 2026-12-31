package com.mo_guang.ctpp.client;

import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Key;
import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.api.IBlockStressValues;
import com.mo_guang.ctpp.client.ponder.CTPPPonderPlugin;
import com.mo_guang.ctpp.client.renderer.CTPPToolboxCurioRenderer;
import com.mo_guang.ctpp.client.renderer.CTPPToolboxRenderer;
import com.mo_guang.ctpp.client.renderer.ElectricArmRenderer;
import com.mo_guang.ctpp.client.renderer.VoltageTerminalRenderer;
import com.mo_guang.ctpp.client.toolbox.CTPPToolboxOverlay;
import com.mo_guang.ctpp.common.CommonProxy;
import com.mo_guang.ctpp.common.machine.market.MarketTicket;
import com.mo_guang.ctpp.registry.CTPPBlockEntities;
import com.mo_guang.ctpp.registry.CTPPBlocks;
import com.mo_guang.ctpp.registry.CTPPMachines;
import com.mo_guang.ctpp.registry.CTPPMarketItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

public class ClientProxy extends CommonProxy {

    public ClientProxy() {
        super();
        // Flywheel 在 RegisterAdditional 时收集部件模型，可能早于客户端 setup 队列执行。
        CTPPPartialModels.init();
        ElectricArmRenderer.init();
    }

    @Key("key.ctpp.open_nearest_toolbox")
    @EN("Open the toolbox in inventory or near by")
    @CN("打开身上或附近的工具箱")
    static Lang openToolbox;

    public static final KeyMapping OPEN_NEAREST = new KeyMapping(openToolbox.key(),
            KeyConflictContext.IN_GAME, KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_B), "CT++");

    @SubscribeEvent
    public void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_NEAREST);
    }

    @SubscribeEvent
    public void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var market = CTPPMachines.KINETIC_MARKET;
            for (var arm : CTPPMachines.ELECTRIC_ARM) {
                if (arm != null)
                    BlockEntityRenderers.register(arm.getBlockEntityType(), ctx -> new ElectricArmRenderer());
            }
            var block = market.getBlock();
            BlockStressValues.IMPACTS.register(block, () -> IBlockStressValues.getImpact(block));
            TooltipModifier.REGISTRY.register(market.getItem(), new KineticStats(block));
            ItemProperties.register(CTPPMarketItems.MARKET_TICKET.get(), CTPP.id("blank"),
                    (stack, level, entity, seed) -> MarketTicket.getEntries(stack).isEmpty() ? 1.0f : 0.0f);
            PonderIndex.addPlugin(new CTPPPonderPlugin());
            SimpleBlockEntityVisualizer.builder(CTPPBlockEntities.GENERATOR_COIL.get())
                    .factory(GeneratorCoilVisual::new)
                    .skipVanillaRender(be -> true)
                    .apply();
            BlockEntityRenderers.register(CTPPBlockEntities.GENERATOR_COIL.get(), GeneratorCoilRenderer::new);
            BlockEntityRenderers.register(CTPPBlockEntities.TOOLBOX.get(), CTPPToolboxRenderer::new);
            BlockEntityRenderers.register(CTPPBlockEntities.VOLTAGE_TERMINAL.get(), VoltageTerminalRenderer::new);
            for (int i = 0; i < CTPPBlocks.TOOLBOXES.length; i++) {
                CuriosRendererRegistry.register(CTPPBlocks.TOOLBOXES[i].get().asItem(),
                        () -> CTPPToolboxCurioRenderer.INSTANCE);
            }
        });
    }

    @SubscribeEvent
    public void registerGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "ctpp_toolbox", CTPPToolboxOverlay.OVERLAY);
    }
}
