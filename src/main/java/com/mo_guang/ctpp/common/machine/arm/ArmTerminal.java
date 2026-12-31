package com.mo_guang.ctpp.common.machine.arm;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.cover.data.TransferMode;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.common.network.GTNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import com.mo_guang.ctpp.network.packet.ArmTargetActionPacket.Change;
import com.mo_guang.ctpp.network.packet.OpenArmPacket;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import org.jetbrains.annotations.Nullable;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;
import tech.vixhentx.mcmod.ctnhlib.network.packets.BlockHighlightPacket;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import static com.lowdragmc.lowdraglib.networking.LDLNetworking.NETWORK;

@Prefix("electric_arm")
public final class ArmTerminal {

    @CN("用 GT 终端依次右击机械臂和目标，再潜行右击打开设置")
    @EN("Use a GT terminal on the arm, then a target. Sneak-use to edit.")
    public static Lang instructions;
    @CN("空手右击机械臂，查看和编辑目标列表")
    @EN("Right-click the arm with an empty hand to view and edit targets.")
    public static Lang listHint;
    @CN("半径 %s 格 · 最多 %s 个目标")
    @EN("Range: %s blocks · Targets: %s")
    public static Lang limits;
    @CN("每次最多 %s 件 · 每 %s tick 搬运一次")
    @EN("Up to %s items every %s ticks")
    private static Lang throughput;
    @CN("已选中机械臂。右击目标，再潜行右击打开设置")
    @EN("Arm selected. Choose targets, then sneak-use to edit.")
    private static Lang picked;
    @CN("已选 %s 个目标。继续选点或潜行右击设置")
    @EN("Selected %s targets. Add more or sneak-use to configure.")
    private static Lang selected;
    @CN("目标无效、超出范围或无权操作")
    @EN("Invalid target, out of range or access denied")
    private static Lang invalid;
    @CN("机械臂目标已更新")
    @EN("Arm targets updated")
    private static Lang saved;
    @CN("已取消选点")
    @EN("Selection cleared")
    private static Lang cleared;
    @CN("目标列表")
    @EN("Arm targets")
    public static Lang list;
    @CN("目标设置")
    @EN("Target settings")
    public static Lang edit;
    @CN("定位")
    @EN("Locate")
    public static Lang locate;
    @CN("保存")
    @EN("Save")
    public static Lang save;
    @CN("移除")
    @EN("Remove")
    public static Lang remove;
    @CN("输入 · 从目标取出")
    @EN("Input · Take from target")
    public static Lang input;
    @CN("输出 · 放入目标")
    @EN("Output · Deliver to target")
    public static Lang output;
    @CN("保留库存")
    @EN("Reserve")
    public static Lang reserve;
    @CN("补至库存")
    @EN("Stock up to")
    public static Lang stock;
    @CN("每次搬运")
    @EN("Batch size")
    public static Lang batch;
    @CN("尚未绑定目标")
    @EN("No targets yet")
    public static Lang empty;
    @CN("已满，或数量超出范围")
    @EN("Target limit reached or invalid amount")
    public static Lang full;
    @CN("需要可读取库存的容器")
    @EN("Requires readable inventory")
    public static Lang unreadable;
    @CN("放置点只能作为输出")
    @EN("This point only accepts deliveries")
    public static Lang depositOnly;

    @CN("过滤器")
    @EN("Filter")
    public static Lang filter;
    @CN("选择背包中的 GT 过滤卡、机械动力过滤器或物品样本")
    @EN("Pick a GT card, Create filter or item sample")
    public static Lang filterHelp;
    @CN("清除过滤")
    @EN("Clear filter")
    public static Lang clearFilter;
    @CN("编辑")
    @EN("Edit")
    public static Lang editButton;
    @CN("全部保存")
    @EN("Save all")
    public static Lang saveAll;

    private static final String KEY = "CTPPElectricArm";

    private record Session(ElectricArmMachine arm, Map<BlockPos, ArmTarget> allowed, long expires, boolean terminal) {}

    private static final Map<ServerPlayer, Session> EDITORS = new WeakHashMap<>();

    private ArmTerminal() {}

    public static MutableComponent throughput(int tier) {
        return throughput.translate(ElectricArmMachine.capacity(tier), ElectricArmMachine.cycleTicks(tier));
    }

    public static boolean click(Player player, ItemStack stack, @Nullable BlockPos pos, Direction side) {
        if (!stack.is(GTItems.TERMINAL.get()) || player.isSpectator()) return false;
        var level = player.level();
        var tag = stack.getTagElement(KEY);
        boolean active = tag != null && tag.getString("Dimension").equals(level.dimension().location().toString()) &&
                tag.getLong("Expires") >= level.getGameTime();
        boolean clickedArm = pos != null && MetaMachine.getMachine(level, pos) instanceof ElectricArmMachine;
        if (!clickedArm && (!active || pos == null && !player.isShiftKeyDown())) return false;
        if (!(player instanceof ServerPlayer sp)) return true;
        BlockPos origin = active ? BlockPos.of(tag.getLong("Arm")) : null;
        if (clickedArm && !pos.equals(origin)) {
            if (!allowed(sp, pos)) return true;
            stack.removeTagKey(KEY);
            tag = stack.getOrCreateTagElement(KEY);
            tag.putLong("Arm", pos.asLong());
            tag.putString("Dimension", level.dimension().location().toString());
            tag.putLong("Expires", level.getGameTime() + 1200);
            sp.displayClientMessage(picked.translate(), true);
            return true;
        }
        if (origin == null || !allowed(sp, origin)) {
            stack.removeTagKey(KEY);
            sp.displayClientMessage(invalid.translate(), true);
            return true;
        }
        var arm = (ElectricArmMachine) MetaMachine.getMachine(level, origin);
        var points = tag.getList("Targets", Tag.TAG_COMPOUND);
        if (player.isShiftKeyDown() && !points.isEmpty()) {
            open(sp, arm, points);
            stack.removeTagKey(KEY);
        } else if (pos == null || clickedArm) {
            stack.removeTagKey(KEY);
            sp.displayClientMessage(cleared.translate(), true);
        } else {
            BlockPos offset = pos.subtract(origin);
            var target = new ArmTarget(offset, side, IO.OUT, TransferMode.TRANSFER_ANY, 1);
            if (!arm.inRange(offset) || !target.valid(level, origin)) {
                sp.displayClientMessage(invalid.translate(), true);
                return true;
            }
            points.removeIf(t -> ((CompoundTag) t).getLong("Offset") == offset.asLong());
            if (points.size() >= ElectricArmMachine.slots(arm.getTier())) {
                sp.displayClientMessage(full.translate(), true);
                return true;
            }
            points.add(target.location());
            if (player.isShiftKeyDown()) {
                open(sp, arm, points);
                stack.removeTagKey(KEY);
            } else {
                tag.put("Targets", points);
                sp.displayClientMessage(selected.translate(points.size()), true);
            }
        }
        return true;
    }

    private static boolean allowed(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        return !player.isSpectator() && player.mayBuild() && level.hasChunkAt(pos) && level.mayInteract(player, pos) &&
                MetaMachine.getMachine(level, pos) instanceof ElectricArmMachine arm &&
                pos.closerToCenterThan(player.position(), ElectricArmMachine.range(arm.getTier()) + 6) &&
                MachineOwner.canOpenOwnerMachine(player, arm);
    }

    static void openList(ServerPlayer player, ElectricArmMachine arm) {
        if (allowed(player, arm.getPos())) open(player, arm, new ListTag());
        else player.displayClientMessage(invalid.translate(), true);
    }

    private static void open(ServerPlayer player, ElectricArmMachine arm, ListTag points) {
        var targets = arm.transfer.targets();
        var allowed = new LinkedHashMap<BlockPos, ArmTarget>();
        targets.forEach(t -> allowed.put(t.offset(), t));
        var editing = new ArrayList<ArmTarget>();
        if (points.size() > ElectricArmMachine.slots(arm.getTier())) return;
        for (Tag entry : points) {
            var tag = (CompoundTag) entry;
            var offset = BlockPos.of(tag.getLong("Offset"));
            if (!arm.inRange(offset)) return;
            Direction side = Direction.byName(tag.getString("Face").toLowerCase(Locale.ROOT));
            if (side == null) return;
            var target = allowed.get(offset);
            if (target == null) {
                var probe = new ArmTarget(offset, side, IO.IN, TransferMode.TRANSFER_ANY, 1);
                boolean input = allowed.values().stream().noneMatch(t -> t.io() == IO.IN) &&
                        !(probe.resolve(arm.getLevel(), arm.getPos()) instanceof DepositOnlyArmInteractionPoint);
                target = input ? probe : new ArmTarget(offset, side, IO.OUT, TransferMode.TRANSFER_ANY, 1);
            } else if (target.face() != side) {
                target = new ArmTarget(offset, side, target.io(), target.mode(), target.amount(), target.filter());
            }
            allowed.put(offset, target);
            editing.add(target);
        }
        if (allowed.size() > ElectricArmMachine.slots(arm.getTier())) {
            player.displayClientMessage(full.translate(), true);
            return;
        }
        EDITORS.put(player, new Session(arm, allowed, player.level().getGameTime() + 6000, !points.isEmpty()));
        GTNetwork.sendToPlayer(player, new OpenArmPacket(arm.getPos(), arm.getTier(), targets, editing));
    }

    @Nullable
    private static Session takeSession(ServerPlayer player) {
        var session = EDITORS.remove(player);
        if (session == null) return null;
        var arm = session.arm();
        if (arm.getLevel() != player.level() || player.level().getGameTime() > session.expires() ||
                !allowed(player, arm.getPos()) || MetaMachine.getMachine(player.level(), arm.getPos()) != arm)
            return null;
        if (session.terminal() && !player.getMainHandItem().is(GTItems.TERMINAL.get()) &&
                !player.getOffhandItem().is(GTItems.TERMINAL.get()))
            return null;
        return session;
    }

    public static void locate(ServerPlayer player, BlockPos offset) {
        var session = takeSession(player);
        if (session == null || !session.allowed().containsKey(offset) ||
                session.arm().transfer.targets().stream().noneMatch(t -> t.offset().equals(offset))) {
            player.displayClientMessage(invalid.translate(), true);
            return;
        }
        var pos = session.arm().getPos().offset(offset);
        NETWORK.sendToPlayer(new BlockHighlightPacket(pos), player);
        player.displayClientMessage(Component.literal(pos.toShortString()), true);
    }

    public static void apply(ServerPlayer player, List<Change> changes) {
        var session = takeSession(player);
        boolean ok = session != null && !changes.isEmpty() && update(player, session, changes);
        player.displayClientMessage((ok ? saved : invalid).translate(), true);
    }

    private static boolean update(ServerPlayer player, Session session, List<Change> changes) {
        var updates = new ArrayList<ArmTarget>();
        var removals = new ArrayList<BlockPos>();
        for (Change change : changes) {
            ArmTarget old = session.allowed.remove(change.offset());
            if (old == null) return false;
            if (change.remove()) {
                removals.add(old.offset());
                continue;
            }
            // Resolve ghost samples server-side. The client sends only a player inventory index.
            int slot = change.filterSlot();
            ArmFilter filter;
            if (slot == Change.KEEP) filter = old.filter();
            else if (slot == Change.CLEAR) filter = ArmFilter.EMPTY;
            else {
                if (slot < 0 || slot >= 36) return false;
                var sample = player.getInventory().getItem(slot);
                if (sample.isEmpty()) return false;
                filter = new ArmFilter(sample);
            }
            updates.add(new ArmTarget(old.offset(), old.face(), change.io(), change.mode(), change.amount(), filter));
        }
        return session.arm.transfer.configure(updates, removals);
    }
}
