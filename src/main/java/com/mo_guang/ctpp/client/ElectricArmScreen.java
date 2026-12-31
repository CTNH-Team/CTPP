package com.mo_guang.ctpp.client;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.common.cover.data.TransferMode;
import com.gregtechceu.gtceu.common.network.GTNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import com.mo_guang.ctpp.common.machine.arm.ArmTarget;
import com.mo_guang.ctpp.common.machine.arm.ArmTerminal;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import com.mo_guang.ctpp.network.packet.ArmTargetActionPacket;
import com.mo_guang.ctpp.network.packet.ArmTargetActionPacket.Change;
import com.mo_guang.ctpp.network.packet.OpenArmPacket;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.gregtechceu.gtceu.common.cover.data.TransferMode.*;

public final class ElectricArmScreen extends Screen {

    private static final int WIDTH = 274, HEIGHT = 192, ROWS = 4;
    private final OpenArmPacket data;
    private int x, y, page;
    private ArmTarget editing;
    private final Map<BlockPos, Change> drafts = new LinkedHashMap<>();
    private int filterSlot, index;
    private boolean picking;
    private IO io;
    private TransferMode mode;
    private String amount;
    private EditBox field;
    private Button save;

    public static void open(OpenArmPacket data) {
        Minecraft.getInstance().setScreen(new ElectricArmScreen(data));
    }

    private ElectricArmScreen(OpenArmPacket data) {
        super(ArmTerminal.list.translate());
        this.data = data;
        for (var target : data.editing()) drafts.put(target.offset(),
                new Change(target.offset(), target.io(), target.mode(), target.amount(), Change.KEEP, false));
        if (!data.editing().isEmpty()) select(data.editing().get(0));
    }

    private void select(ArmTarget target) {
        editing = target;
        if (target == null) return;
        var draft = drafts.get(target.offset());
        io = draft == null ? target.io() : draft.io();
        mode = draft == null ? target.mode() : draft.mode();
        amount = Integer.toString(draft == null ? target.amount() : draft.amount());
        filterSlot = draft == null ? Change.KEEP : draft.filterSlot();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        x = (width - WIDTH) / 2;
        y = (height - HEIGHT) / 2;
        rebuild();
    }

    private Button button(int dx, int dy, int w, Component label, Runnable action) {
        return addRenderableWidget(Button.builder(label, b -> action.run()).bounds(x + dx, y + dy, w, 20).build());
    }

    private void rebuild() {
        clearWidgets();
        if (editing == null) {
            for (int i = 0; i < ROWS && page * ROWS + i < data.targets().size(); i++) {
                var target = data.targets().get(page * ROWS + i);
                int row = 33 + i * 32;
                button(164, row, 44, ArmTerminal.locate.translate(), () -> locate(target));
                button(210, row, 54, ArmTerminal.editButton.translate(), () -> {
                    select(target);
                    rebuild();
                });
            }
            button(10, 163, 24, Component.literal("<"), () -> {
                page--;
                rebuild();
            }).active = page > 0;
            button(78, 163, 24, Component.literal(">"), () -> {
                page++;
                rebuild();
            }).active = (page + 1) * ROWS < data.targets().size();
            button(188, 163, 76, CommonComponents.GUI_DONE, this::onClose);
            return;
        }
        if (picking) {
            for (int i = 0; i < 36; i++) {
                int slot = (i + 9) % 36;
                var stack = minecraft.player.getInventory().getItem(slot);
                if (stack.isEmpty()) continue;
                var button = button(29 + i % 9 * 24, 52 + i / 9 * 24, 20, Component.empty(), () -> {
                    filterSlot = slot;
                    picking = false;
                    rebuild();
                });
                button.setTooltip(Tooltip.create(stack.getHoverName()));
            }
            button(10, 163, 90, CommonComponents.GUI_CANCEL, () -> {
                picking = false;
                rebuild();
            });
            button(154, 163, 110, ArmTerminal.clearFilter.translate(), () -> {
                filterSlot = Change.CLEAR;
                picking = false;
                rebuild();
            });
            return;
        }
        if (data.editing().size() > 1) {
            button(10, 29, 22, Component.literal("<"), () -> switchTarget(-1));
            button(242, 29, 22, Component.literal(">"), () -> switchTarget(1));
        }
        button(37, 56, 154, (io == IO.IN ? ArmTerminal.input : ArmTerminal.output).translate(), () -> {
            io = io == IO.IN ? IO.OUT : IO.IN;
            rebuild();
        });
        button(37, 80, 154, Component.translatable(mode.getTooltip()), () -> {
            mode = TransferMode.values()[(mode.ordinal() + 1) % TransferMode.values().length];
            rebuild();
        });
        button(195, 56, 68, ArmTerminal.filter.translate(), () -> {
            picking = true;
            rebuild();
        });
        if (mode != TRANSFER_ANY) {
            field = addRenderableWidget(new EditBox(font, x + 140, y + 107, 64, 16, amountLabel()));
            field.setMaxLength(4);
            field.setFilter(s -> s.matches("[0-9]*"));
            field.setValue(amount);
            field.setResponder(s -> amount = s);
            button(112, 105, 22, Component.literal("-"), () -> adjust(-1));
            button(210, 105, 22, Component.literal("+"), () -> adjust(1));
        }
        button(10, 163, 76, CommonComponents.GUI_CANCEL, () -> {
            if (!data.editing().isEmpty()) onClose();
            else {
                select(null);
                rebuild();
            }
        });
        if (existing() && data.editing().size() <= 1)
            button(94, 163, 76, ArmTerminal.remove.translate(), () -> submit(true));
        save = button(188, 163, 76, (data.editing().size() > 1 ? ArmTerminal.saveAll : ArmTerminal.save).translate(),
                () -> submit(false));
    }

    private Component amountLabel() {
        return (mode == TRANSFER_EXACT ? ArmTerminal.batch : io == IO.IN ? ArmTerminal.reserve : ArmTerminal.stock)
                .translate();
    }

    private int maximum() {
        return mode == TRANSFER_EXACT ? ElectricArmMachine.capacity(data.tier()) : ArmTarget.MAX_AMOUNT;
    }

    private int value() {
        return mode == TRANSFER_ANY ? 1 : amount.isEmpty() ? 0 : Integer.parseInt(amount);
    }

    private void adjust(int step) {
        field.setValue(String.valueOf(Math.max(1, Math.min(maximum(), value() + step * (hasShiftDown() ? 8 : 1)))));
    }

    private boolean existing() {
        return data.targets().stream().anyMatch(t -> t.offset().equals(editing.offset()));
    }

    private void storeDraft(boolean remove) {
        drafts.put(editing.offset(), new Change(editing.offset(), io, mode, value(), filterSlot, remove));
    }

    private void switchTarget(int step) {
        if (!save.active) return;
        storeDraft(false);
        index = Math.floorMod(index + step, data.editing().size());
        select(data.editing().get(index));
        rebuild();
    }

    private ItemStack sample() {
        if (filterSlot == Change.KEEP) return editing.filter().sample();
        return filterSlot == Change.CLEAR ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(filterSlot);
    }

    private void submit(boolean remove) {
        storeDraft(remove);
        GTNetwork.sendToServer(ArmTargetActionPacket.save(List.copyOf(drafts.values())));
        onClose();
    }

    private void locate(ArmTarget target) {
        GTNetwork.sendToServer(ArmTargetActionPacket.locate(target.offset()));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        GuiTextures.BACKGROUND.draw(g, mx, my, x, y, WIDTH, HEIGHT);
        g.fill(x + 5, y + 5, x + WIDTH - 5, y + 24, 0xff303941);
        g.drawString(font, editing == null ? title : ArmTerminal.edit.translate(), x + 11, y + 10, 0xffffff);
        String count = data.editing().size() > 1 ? (index + 1) + " / " + data.editing().size() :
                GTValues.VN[data.tier()] + "   " + data.targets().size() + " / " +
                        ElectricArmMachine.slots(data.tier());
        g.drawString(font, count, x + WIDTH - 11 - font.width(count), y + 10, 0xa6e7ee);
        if (editing == null) {
            if (data.targets().isEmpty())
                g.drawCenteredString(font, ArmTerminal.empty.translate(), x + 137, y + 86, 0xffffff);
            for (int i = 0; i < ROWS && page * ROWS + i < data.targets().size(); i++) {
                var target = data.targets().get(page * ROWS + i);
                int row = y + 29 + i * 32;
                g.fill(x + 9, row, x + 162, row + 28, 0xff363e45);
                g.fill(x + 9, row, x + 12, row + 28, target.io() == IO.IN ? 0xff7fcde0 : 0xffddc166);
                target.io().getIcon().draw(g, mx, my, x + 14, row + 5, 18, 18);
                String coords = data.arm().offset(target.offset()).toShortString();
                int coordWidth = Math.min(92, font.width(coords));
                name(g, target, row + 3, 119 - coordWidth);
                g.drawString(font, font.plainSubstrByWidth(coords, coordWidth), x + 158 - coordWidth, row + 3, 0xb8dbe3,
                        false);
                String suffix = target.mode() == TRANSFER_ANY ? "" : " × " + target.amount();
                g.drawString(font, Component.translatable(target.mode().getTooltip()).append(suffix), x + 35, row + 16,
                        0xb8dbe3, false);
                if (mx >= x + 9 && mx < x + 162 && my >= row && my < row + 28) {
                    var info = Component.literal(coords + " · ").append(target.face().getName());
                    if (!target.filter().sample().isEmpty())
                        info.append(" · ").append(target.filter().sample().getHoverName());
                    setTooltipForNextRenderPass(info);
                }
            }
            g.drawCenteredString(font, (page + 1) + " / " + Math.max(1, (data.targets().size() + ROWS - 1) / ROWS),
                    x + 56, y + 169, 0xffffff);
        } else if (picking) {
            g.drawString(font, ArmTerminal.filterHelp.translate(), x + 12, y + 33, 0x303941, false);
        } else {
            g.fill(x + 10, y + 28, x + 264, y + 51, 0xff363e45);
            BlockPos pos = data.arm().offset(editing.offset());
            if (data.editing().size() <= 1 && minecraft.level.hasChunkAt(pos))
                g.renderItem(minecraft.level.getBlockState(pos).getBlock().asItem().getDefaultInstance(), x + 14,
                        y + 31);
            String coords = pos.toShortString();
            name(g, editing, y + 35, 198 - font.width(coords));
            g.drawString(font, coords, x + 237 - font.width(coords), y + 35, 0xb8dbe3, false);
            io.getIcon().draw(g, mx, my, x + 12, y + 57, 18, 18);
            mode.getIcon().draw(g, mx, my, x + 12, y + 81, 18, 18);
            g.fill(x + 219, y + 80, x + 239, y + 100, 0xff353840);
            g.renderItem(sample(), x + 221, y + 82);
            if (mode != TRANSFER_ANY) {
                g.drawString(font, amountLabel(), x + 13, y + 111, 0x303941, false);
                g.drawString(font, "1–" + maximum(), x + 140, y + 129, 0x484e54, false);
            }
            var error = value() < 1 || value() > maximum() ? ArmTerminal.full : null;
            var point = editing.resolve(minecraft.level, data.arm());
            if (mode == KEEP_EXACT && point != null &&
                    !ArmTarget.canReadStock(editing.inventory(minecraft.level, data.arm())))
                error = ArmTerminal.unreadable;
            if (io == IO.IN && point instanceof DepositOnlyArmInteractionPoint) error = ArmTerminal.depositOnly;
            save.active = error == null;
            if (error != null) g.drawString(font, error.translate(), x + 12, y + 144, 0x9c2323, false);
            else g.drawString(font, ArmTerminal.throughput(data.tier()), x + 12, y + 144, 0x484e54, false);
        }
        super.render(g, mx, my, pt);
        if (picking) {
            for (int i = 0; i < 36; i++) {
                int sx = x + 29 + i % 9 * 24, sy = y + 52 + i / 9 * 24;
                var stack = minecraft.player.getInventory().getItem((i + 9) % 36);
                if (stack.isEmpty()) g.fill(sx, sy, sx + 20, sy + 20, 0xff777b82);
                else g.renderItem(stack, sx + 2, sy + 2);
            }
        } else
            if (editing != null && !sample().isEmpty() && mx >= x + 219 && mx < x + 239 && my >= y + 80 && my < y + 100)
                g.renderTooltip(font, sample(), mx, my);
    }

    private void name(GuiGraphics g, ArmTarget target, int row, int maxWidth) {
        var pos = data.arm().offset(target.offset());
        String name = minecraft.level.hasChunkAt(pos) ?
                minecraft.level.getBlockState(pos).getBlock().getName().getString() : pos.toShortString();
        g.drawString(font, font.plainSubstrByWidth(name, maxWidth), x + 35, row, 0xffffff, false);
    }
}
