package com.mo_guang.ctpp.common.machine.market;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.UITemplate;
import com.gregtechceu.gtceu.api.gui.widget.PhantomFluidWidget;
import com.gregtechceu.gtceu.api.gui.widget.PhantomSlotWidget;

import com.lowdragmc.lowdraglib.gui.factory.HeldItemUIFactory.HeldItemHolder;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextTextureWidget;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.ctnhlang.CN;
import com.ctnhlang.Category;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import com.mo_guang.ctpp.common.item.MarketTicketItem;
import com.mo_guang.ctpp.registry.CTPPMarketItems;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.ArrayList;
import java.util.function.Supplier;

@Prefix("market")
@Category("machine")
public final class MarketTicketEditor {

    @CN("新建票据")
    @EN("New ticket")
    private static Lang editor_new;

    @CN("编辑票据")
    @EN("Edit ticket")
    private static Lang editor_edit;

    @CN("从 JEI 拖入或放入物品、流体容器")
    @EN("Drag from JEI or use an item or filled container")
    private static Lang editor_sample;

    @CN("物品")
    @EN("Item")
    private static Lang editor_item;

    @CN("流体")
    @EN("Fluid")
    private static Lang editor_fluid;

    @CN("清空本条")
    @EN("Clear line")
    private static Lang editor_clear;

    @CN("铜币 / mB")
    @EN("Copper / mB")
    private static Lang editor_mb;

    @CN("铜币 / 个")
    @EN("Copper / item")
    private static Lang editor_price;

    @CN("次数 (-1 无限)")
    @EN("Limit (-1: inf.)")
    private static Lang editor_quota;

    @CN("条目超过 8 条，无法保存")
    @EN("Too many lines to edit")
    private static Lang editor_overflow;

    @CN("单价须为正整数，次数须为 -1 或非负整数")
    @EN("Price must be positive; limit must be -1 or more")
    private static Lang editor_invalid;

    @CN("保存")
    @EN("Save")
    private static Lang ticket_save;

    @CN("保存将更新手中票据")
    @EN("Save updates the held ticket")
    private static Lang ticket_hint;

    @CN("已保存到手持票据")
    @EN("Held ticket saved")
    private static Lang ticket_saved;

    private MarketTicketEditor() {}

    public static ModularUI createEditor(Player player, HeldItemHolder holder) {
        ModularUI ui = new ModularUI(196, 218, holder, player).background(GuiTextures.BACKGROUND);
        new Editor(player, ui, holder);
        return ui;
    }

    private static class Line {

        AEKey goods;
        String price = "1";
        String quota = "-1";
        TradeRestriction direction = TradeRestriction.SELL_ONLY;

        Line() {}

        Line(TradeEntry entry) {
            goods = entry.content();
            price = Long.toString(entry.price());
            quota = Integer.toString(entry.remainingTrades());
            direction = entry.restriction();
        }
    }

    private static class Editor {

        private final Player player;
        private final HeldItemHolder held;
        private final ModularUI ui;
        private final Line[] lines = new Line[MarketTicket.MAX_ENTRIES];
        private int index;
        private Component message;
        private final FluidTank fluidSample = new FluidTank(1);
        private final ItemSample itemSample = new ItemSample();

        private class ItemSample extends ItemStackHandler {

            ItemSample() {
                super(1);
            }

            // Changing pages must never write the preview back into an existing ticket line.
            void display(AEKey goods) {
                stacks.set(0, goods instanceof AEItemKey item ? item.toStack(1) : ItemStack.EMPTY);
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (player.level().isClientSide || !MarketTicketItem.canEdit(player)) return;
                ItemStack stack = getStackInSlot(slot);
                if (!stack.isEmpty() && validSample(stack)) {
                    line().goods = AEItemKey.of(stack.copyWithCount(1));
                    fluidSample.setFluid(FluidStack.EMPTY);
                    message = ticket_hint.translate();
                } else if (line().goods instanceof AEItemKey) {
                    line().goods = null;
                }
            }
        }

        Editor(Player player, ModularUI ui, HeldItemHolder held) {
            this.held = held;
            this.player = player;
            this.ui = ui;
            load(held.getHeld());
            ui.widget(new ImageWidget(9, 8, 16, 16, new ItemStackTexture(held.getHeld())));
            label(29, 11, 91, () -> MarketTicket.getEntries(held.getHeld()).isEmpty() ?
                    editor_new.translate() : editor_edit.translate());
            button(122, 7, 18, "<", () -> move(-1));
            label(141, 11, 28, () -> Component.literal((index + 1) + "/" + lines.length));
            button(170, 7, 18, ">", () -> move(1));
            label(8, 31, 180, () -> line().goods == null ? editor_sample.translate() : line().goods.getDisplayName());
            ui.widget(new PhantomSlotWidget(itemSample, 0, 8, 46, Editor::validSample)
                    .setMaxStackSize(1).setClearSlotOnRightClick(true).setBackground(GuiTextures.SLOT));
            label(27, 50, 33, () -> editor_item.translate());
            // TankWidget syncs the preview tank. Disable the separate locked-fluid overlay.
            var fluid = new PhantomFluidWidget(fluidSample, 0, 63, 46, 18, 18,
                    () -> FluidStack.EMPTY, this::selectFluid);
            fluid.setShowAmount(false);
            ui.widget(fluid.setBackground(GuiTextures.FLUID_SLOT));
            label(82, 50, 35, () -> editor_fluid.translate());
            button(120, 46, 68, editor_clear.key(), () -> {
                lines[index] = new Line();
                refreshSamples();
            });
            label(8, 68, 87,
                    () -> line().goods instanceof AEFluidKey ? editor_mb.translate() : editor_price.translate());
            label(99, 68, 89, () -> editor_quota.translate());
            ui.widget(new TextFieldWidget(8, 80, 87, 15, () -> line().price, value -> line().price = value)
                    .setMaxStringLength(19));
            ui.widget(new TextFieldWidget(99, 80, 89, 15, () -> line().quota, value -> line().quota = value)
                    .setMaxStringLength(10));
            button(8, 99, 103, "", () -> {
                var modes = TradeRestriction.values();
                line().direction = modes[(line().direction.ordinal() + 1) % modes.length];
            });
            label(10, 103, 99, () -> TradeEntry.restrictionName(line().direction));
            button(114, 99, 74, ticket_save.key(), this::save);
            label(8, 121, 180, () -> message);
            ui.widget(UITemplate.bindPlayerInventory(player.getInventory(), GuiTextures.SLOT, 17, 136, true));
        }

        private void label(int x, int y, int width, Supplier<Component> value) {
            var text = new TextTextureWidget(x, y, width, 10);
            text.setText(value);
            text.textureStyle(t -> t.setWidth(width).setType(TextTexture.TextType.ROLL));
            ui.widget(text);
        }

        private void button(int x, int y, int width, String title, Runnable action) {
            ui.widget(new ButtonWidget(x, y, width, 18,
                    new GuiTextureGroup(GuiTextures.VANILLA_BUTTON, new TextTexture(title)), click -> {
                        if (!click.isRemote && MarketTicketItem.canEdit(player)) {
                            message = ticket_hint.translate();
                            action.run();
                        }
                    }));
        }

        private Line line() {
            return lines[index];
        }

        private void move(int delta) {
            index = Math.floorMod(index + delta, lines.length);
            refreshSamples();
        }

        private void load(ItemStack ticket) {
            var entries = MarketTicket.getEntries(ticket);
            for (int i = 0; i < lines.length; i++) {
                lines[i] = i < entries.size() ? new Line(entries.get(i)) : new Line();
            }
            index = 0;
            refreshSamples();
            message = ticket_hint.translate();
        }

        private static boolean validSample(ItemStack stack) {
            return !stack.is(CTPPMarketItems.MARKET_TICKET.get()) && !MarketTicket.isTicket(stack);
        }

        private void selectFluid(FluidStack stack) {
            if (player.level().isClientSide || !MarketTicketItem.canEdit(player)) return;
            if (stack.isEmpty() && !(line().goods instanceof AEFluidKey)) return;
            line().goods = stack.isEmpty() ? null : AEFluidKey.of(stack);
            message = ticket_hint.translate();
            refreshSamples();
        }

        private void refreshSamples() {
            if (player.level().isClientSide) return;
            AEKey goods = line().goods;
            itemSample.display(goods);
            fluidSample.setFluid(goods instanceof AEFluidKey fluid ? fluid.toStack(1) : FluidStack.EMPTY);
        }

        private void save() {
            ItemStack original = held.getHeld();
            if (!original.is(CTPPMarketItems.MARKET_TICKET.get()) || original.getCount() != 1 ||
                    player.getItemInHand(held.getHand()) != original) {
                player.closeContainer();
                return;
            }
            if (MarketTicket.entryCount(original) > lines.length) {
                message = editor_overflow.translate();
                return;
            }
            var entries = new ArrayList<TradeEntry>();
            for (int i = 0; i < lines.length; i++) {
                Line line = lines[i];
                if (line.goods == null) continue;
                try {
                    long price = Long.parseLong(line.price);
                    int quota = Integer.parseInt(line.quota);
                    if (price <= 0 || quota < -1) throw new NumberFormatException();
                    entries.add(new TradeEntry(line.goods, price, line.direction, quota));
                } catch (NumberFormatException invalid) {
                    index = i;
                    refreshSamples();
                    message = editor_invalid.translate();
                    return;
                }
            }
            if (entries.isEmpty()) {
                message = editor_sample.translate();
                return;
            }
            MarketTicket.setEntries(original, entries);
            player.getInventory().setChanged();
            message = ticket_saved.translate();
        }
    }
}
