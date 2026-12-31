package com.mo_guang.ctpp.common.machine.arm;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.gregtechceu.gtceu.common.cover.data.TransferMode.*;
import static com.mo_guang.ctpp.common.machine.arm.ArmTarget.MAX_AMOUNT;

public final class ArmTransfer extends MachineTrait {

    /** A formed multiblock may drive the arm without changing its standalone target list. */
    public interface Controller extends IMultiController {

        ArmAnimation.Frame armFrame(ElectricArmMachine arm, float partialTick);
    }

    private Controller controller;

    public void attachController(Controller owner) {
        if (controller == owner) return;
        controller = owner;
        if (!arm.isRemote()) reset();
    }

    public void detachController(Controller owner) {
        if (controller == owner) controller = null;
    }

    public Controller controller() {
        if (controller != null && (controller.self().isInValid() || !controller.isFormed())) controller = null;
        return controller;
    }

    @Override
    public void onMachineUnload() {
        controller = null;
    }

    private final ElectricArmMachine arm;
    private final Map<BlockPos, ArmTarget> targets = new LinkedHashMap<>();
    private int cooldown, nextInput, nextOutput;
    @DescSynced
    private int size;
    @DescSynced
    private boolean running;
    @DescSynced
    private int progress;
    @DescSynced
    private CompoundTag motion = new CompoundTag();
    private ArmTarget source, destination;
    private ItemStack planned = ItemStack.EMPTY;

    public int size() {
        return size;
    }

    public boolean running() {
        return running;
    }

    public int progress() {
        return progress;
    }

    public int duration() {
        return ElectricArmMachine.cycleTicks(arm.getTier());
    }

    public ArmTransfer(ElectricArmMachine arm) {
        super(arm);
        this.arm = arm;
    }

    public List<ArmTarget> targets() {
        return List.copyOf(targets.values());
    }

    public CompoundTag motion() {
        return motion;
    }

    public boolean configure(List<ArmTarget> updates, List<BlockPos> removals) {
        Map<BlockPos, ArmTarget> next = new LinkedHashMap<>(targets);
        removals.forEach(next::remove);
        for (var target : updates) {
            if (!arm.inRange(target.offset()) || !target.valid(arm.getLevel(), arm.getPos())) return false;
            if (target.mode() == TRANSFER_EXACT && target.amount() > ElectricArmMachine.capacity(arm.getTier()))
                return false;
            if (endpoint(target) == null) return false;
            next.put(target.offset(), target);
        }
        if (next.size() > ElectricArmMachine.slots(arm.getTier())) return false;
        targets.clear();
        targets.putAll(next);
        size = targets.size();
        reset();
        arm.markDirty();
        return true;
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        if (forDrop) return;
        ListTag list = new ListTag();
        targets.values().forEach(target -> list.add(target.save()));
        tag.put("ArmTargets", list);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        targets.clear();
        for (Tag entry : tag.getList("ArmTargets", Tag.TAG_COMPOUND)) {
            ArmTarget target = ArmTarget.load((CompoundTag) entry);
            if (arm.inRange(target.offset())) targets.put(target.offset(), target);
        }
        size = targets.size();
    }

    @Override
    public void onMachineLoad() {
        if (!arm.isRemote()) arm.subscribeServerTick(this::tick);
    }

    private record Endpoint(ArmTarget target, ArmInteractionPoint point, IItemHandler handler) {

        int stock(ItemStack item) {
            int count = 0;
            for (int i = 0; i < handler.getSlots(); i++) {
                var stack = handler.getStackInSlot(i);
                if (ItemStack.isSameItemSameTags(stack, item)) count += stack.getCount();
                if (count >= target.amount() + MAX_AMOUNT) break;
            }
            return count;
        }
    }

    private Endpoint endpoint(ArmTarget target) {
        var point = target.resolve(arm.getLevel(), arm.getPos());
        if (point == null) return null;
        var handler = target.inventory(arm.getLevel(), arm.getPos());
        if (target.mode() == KEEP_EXACT && !ArmTarget.canReadStock(handler)) return null;
        return new Endpoint(target, point, handler);
    }

    private void reset() {
        source = destination = null;
        planned = ItemStack.EMPTY;
        progress = 0;
        running = false;
    }

    private void tick() {
        if (controller() != null) return;
        long cost = GTValues.V[arm.getTier()];
        if (size < 2 || arm.energyContainer.getEnergyStored() < cost ||
                arm.getLevel().hasNeighborSignal(arm.getPos())) {
            running = false;
            return;
        }
        if (source == null) {
            if (cooldown > 0) {
                cooldown--;
                running = false;
                return;
            }
            if (!plan()) {
                cooldown = 4;
                running = false;
                return;
            }
        }
        var from = endpoint(source);
        var to = endpoint(destination);
        if (from == null || to == null) {
            reset();
            return;
        }
        from.point.keepAlive();
        arm.energyContainer.removeEnergy(cost);
        running = true;
        // Inventory ownership changes in one server tick, after the full powered stroke.
        // Recheck the same item and count in case another machine acted during movement.
        if (++progress >= duration()) {
            move(from, to, true);
            reset();
            // Expose the final pose until the next stroke or an idle tick.
            progress = duration();
            running = true;
        }
    }

    private boolean plan() {
        List<Endpoint> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        for (var target : targets.values()) {
            var endpoint = endpoint(target);
            if (endpoint != null) (target.io() == IO.IN ? inputs : outputs).add(endpoint);
        }
        for (int i = 0; i < inputs.size(); i++) {
            int in = (nextInput + i) % inputs.size();
            for (int j = 0; j < outputs.size(); j++) {
                int out = (nextOutput + j) % outputs.size();
                var from = inputs.get(in);
                var to = outputs.get(out);
                planned = move(from, to, false);
                if (planned.isEmpty()) continue;
                source = from.target;
                destination = to.target;
                nextInput = in + 1;
                nextOutput = out + 1;
                var animation = new CompoundTag();
                animation.putLong("Cycle", arm.getLevel().getGameTime());
                animation.put("From", source.location());
                animation.put("To", destination.location());
                animation.put("Item", planned.copyWithCount(1).save(new CompoundTag()));
                motion = animation;
                progress = 0;
                return true;
            }
        }
        return false;
    }

    private ItemStack move(Endpoint from, Endpoint to, boolean execute) {
        if (from.handler != null && from.handler == to.handler) return ItemStack.EMPTY;
        int exact = from.target.mode() == TRANSFER_EXACT ? from.target.amount() : 0;
        if (to.target.mode() == TRANSFER_EXACT) {
            if (exact != 0 && exact != to.target.amount()) return ItemStack.EMPTY;
            exact = to.target.amount();
        }
        int budget = execute ? planned.getCount() : ElectricArmMachine.capacity(arm.getTier());
        if (budget < exact) return ItemStack.EMPTY;
        for (int slot = 0; slot < from.point.getSlotCount(); slot++) {
            ItemStack sample = from.point.extract(slot, true);
            if (sample.isEmpty() || execute && !ItemStack.isSameItemSameTags(planned, sample)) continue;
            if (!from.target.filter().matches(arm.getLevel(), sample) ||
                    !to.target.filter().matches(arm.getLevel(), sample))
                continue;
            int limit = exact > 0 ? exact : budget;
            if (limit > sample.getCount() && exact == 0) {
                limit = extract(from.point, slot, sample, limit, true);
            }
            if (from.target.mode() == KEEP_EXACT) limit = Math.min(limit, from.stock(sample) - from.target.amount());
            if (to.target.mode() == KEEP_EXACT) limit = Math.min(limit, to.target.amount() - to.stock(sample));
            if (limit <= 0 || limit < exact) continue;
            var rest = to.point.insert(sample.copyWithCount(limit), true);
            int count = limit - rest.getCount();
            if (count <= 0 || count < exact) continue;
            if (extract(from.point, slot, sample, count, true) != count) continue;
            if (!execute) return sample.copyWithCount(count);
            int taken = extract(from.point, slot, sample, count, false);
            if (taken == 0) continue;
            if (taken != count) {
                recover(from, sample.copyWithCount(taken));
                return ItemStack.EMPTY;
            }
            var remainder = to.point.insert(sample.copyWithCount(taken), false);
            int delivered = taken - remainder.getCount();
            if (!remainder.isEmpty()) recover(from, remainder);
            return delivered > 0 ? sample.copyWithCount(delivered) : ItemStack.EMPTY;
        }
        return ItemStack.EMPTY;
    }

    private int extract(ArmInteractionPoint point, int first, ItemStack sample, int count, boolean simulate) {
        int total = 0;
        for (int slot = first; slot < point.getSlotCount() && total < count; slot++) {
            var stack = point.extract(slot, count - total, true);
            if (!ItemStack.isSameItemSameTags(stack, sample) || stack.isEmpty() || stack.getCount() > count - total)
                continue;
            if (!simulate) {
                stack = point.extract(slot, stack.getCount(), false);
                if (stack.isEmpty()) break;
                if (!ItemStack.isSameItemSameTags(stack, sample)) {
                    Containers.dropItemStack(arm.getLevel(), arm.getPos().getX() + .5, arm.getPos().getY() + .5,
                            arm.getPos().getZ() + .5, stack);
                    break;
                }
            }
            total += stack.getCount();
        }
        return total;
    }

    // A non-conforming handler can change its answer between simulation and execution.
    private void recover(Endpoint source, ItemStack stack) {
        if (source.handler != null) stack = ItemHandlerHelper.insertItem(source.handler, stack, false);
        if (!stack.isEmpty()) {
            BlockPos pos = source.point.getPos();
            Containers.dropItemStack(arm.getLevel(), pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, stack);
        }
    }
}
