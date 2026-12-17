package com.mo_guang.ctpp.common.machine.market;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.widget.SlotWidget;

import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ProgressTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ProgressWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextTextureWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;

import com.ctnhlang.CN;
import com.ctnhlang.Category;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.client.MarketSlotWidget;
import com.mo_guang.ctpp.client.MarketTankWidget;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** Goods and tickets share nine columns; the tank spans both sections. */
@Prefix("market")
@Category("machine")
final class MarketUI {

    @CN("余额：%s")
    @EN("Balance: %s")
    private static Lang gui_balance;

    @CN("交易中")
    @EN("Trading")
    private static Lang gui_trading;

    /** One slot plus its border, matching {@link GuiTextures#SLOT}. */
    private static final int STEP = 18;

    private static final int PAD = 4;
    private static final int GAP = 2;
    private static final int COLUMNS = 9;
    private static final int MONEY_COLUMNS = 4;
    private static final int TANK_X = PAD + COLUMNS * STEP + GAP;
    private static final int TICKET_Y = PAD + 3 * STEP + GAP;
    private static final int MONEY_Y = TICKET_Y + STEP + GAP;
    private static final int ARROW_SIZE = 20;
    private static final int ARROW_X = PAD + MONEY_COLUMNS * STEP + GAP;
    private static final int DISPLAY_X = ARROW_X + ARROW_SIZE + GAP;
    private static final int DISPLAY_WIDTH = TANK_X + STEP - DISPLAY_X;

    static final int PAGE_WIDTH = TANK_X + STEP + PAD;
    static final int PAGE_HEIGHT = MONEY_Y + 2 * STEP + PAD;

    private MarketUI() {}

    /** Faint slot watermarks identifying each area. */
    private static final ResourceTexture WATERMARK_TICKET = watermark("slot_ticket");
    private static final ResourceTexture WATERMARK_GOODS = watermark("slot_goods");
    private static final ResourceTexture WATERMARK_COIN = watermark("slot_coin");

    private static ResourceTexture watermark(String name) {
        return new ResourceTexture(CTPP.id("textures/gui/" + name + ".png"));
    }

    static void build(WidgetGroup group, TradingMachine machine) {
        // Each grid claims its own kind so shift-click lands in the right region.
        addSlotGrid(group, machine.goodsInventory.storage, PAD, PAD, COLUMNS, WATERMARK_GOODS,
                MarketUI::isGoods);
        addSlotGrid(group, machine.ticketInventory.storage, PAD, TICKET_Y, COLUMNS, WATERMARK_TICKET,
                MarketTicket::isTicket);
        addSlotGrid(group, machine.moneyInventory.storage, PAD, MONEY_Y, MONEY_COLUMNS, WATERMARK_COIN,
                CoinDenominationRegistry::isCoin);

        // setFillDirection is required: the default ALWAYS_FULL ignores the fill ratio.
        group.addWidget(new MarketTankWidget(machine.goodsTank.getStorages()[0],
                TANK_X, PAD, STEP, TICKET_Y + STEP - PAD, true, true)
                .setBackground(GuiTextures.FLUID_SLOT)
                .setFillDirection(ProgressTexture.FillDirection.DOWN_TO_UP));

        group.addWidget(new ProgressWidget(machine::getTradeProgress,
                ARROW_X, MONEY_Y + STEP - ARROW_SIZE / 2, ARROW_SIZE, ARROW_SIZE, GuiTextures.PROGRESS_BAR_ARROW)
                .setFillDirection(ProgressTexture.FillDirection.LEFT_TO_RIGHT));

        WidgetGroup display = new WidgetGroup(DISPLAY_X, MONEY_Y, DISPLAY_WIDTH, 2 * STEP);
        display.setBackground(GuiTextures.DISPLAY);
        display.addWidget(text(6, 0xFFFFC66D,
                () -> gui_balance.translate(CurrencyUtil.format(machine.getMoneyBalance()))));
        display.addWidget(text(20, 0xFFFFFFFF,
                () -> machine.isCharging() ? gui_trading.translate() : machine.getLastResult().describe()));
        group.addWidget(display);
    }

    private static TextTextureWidget text(int y, int colour, Supplier<Component> supplier) {
        int width = DISPLAY_WIDTH - 2 * PAD;
        TextTextureWidget widget = new TextTextureWidget(PAD, y, width, 10);
        widget.setText(supplier);
        widget.textureStyle(texture -> texture.setWidth(width).setType(TextTexture.TextType.ROLL).setColor(colour));
        return widget;
    }

    /** Goods are anything that is neither a ticket nor a coin; those two have their own regions. */
    private static boolean isGoods(ItemStack stack) {
        return !MarketTicket.isTicket(stack) && !CoinDenominationRegistry.isCoin(stack);
    }

    /** @param shiftClickFilter what this region accepts from a shift-click; LowDragLib sorts destinations by index. */
    private static void addSlotGrid(WidgetGroup group, IItemHandlerModifiable handler, int x, int y, int columns,
                                    ResourceTexture watermark, Predicate<ItemStack> shiftClickFilter) {
        for (int index = 0; index < handler.getSlots(); index++) {
            int column = index % columns;
            int row = index / columns;
            SlotWidget slot = new MarketSlotWidget(handler, index, x + column * STEP, y + row * STEP,
                    shiftClickFilter);
            slot.setBackground(slotBackground(watermark));
            group.addWidget(slot);
        }
    }

    /** Slot frame plus watermark; anything opaque over it would flatten the bevel. */
    private static IGuiTexture slotBackground(ResourceTexture watermark) {
        return new GuiTextureGroup(GuiTextures.SLOT, watermark);
    }
}
