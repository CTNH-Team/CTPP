package com.mo_guang.ctpp.common.machine.arm;

import com.gregtechceu.gtceu.api.cover.filter.ItemFilter;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.simibubi.create.content.logistics.filter.FilterItemStack;

import java.util.function.BiPredicate;

/** A ghost copy. Neither the player's card nor the sample is consumed or returned as a drop. */
public final class ArmFilter {

    public static final ArmFilter EMPTY = new ArmFilter(ItemStack.EMPTY);
    private final ItemStack sample;
    private final BiPredicate<Level, ItemStack> matcher;

    public ArmFilter(ItemStack stack) {
        sample = stack.copyWithCount(1);
        if (ItemFilter.FILTERS.containsKey(sample.getItem())) {
            var filter = ItemFilter.loadFilter(sample.copy());
            matcher = (level, item) -> filter.test(item);
        } else {
            matcher = FilterItemStack.of(sample.copy())::test;
        }
    }

    public ItemStack sample() {
        return sample;
    }

    public boolean matches(Level level, ItemStack stack) {
        return matcher.test(level, stack);
    }
}
