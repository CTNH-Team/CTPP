package com.mo_guang.ctpp.data.tags;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.registry.CTPPBlocks;
import com.mo_guang.ctpp.registry.CTPPMachines;
import com.tterrag.registrate.providers.RegistrateItemTagsProvider;

import java.util.Arrays;
import java.util.Objects;

public final class ItemTags {

    public static final TagKey<Item> KINETIC_INPUT_HATCHES = TagKey.create(Registries.ITEM,
            CTPP.id("kinetic_input_hatches"));
    public static final TagKey<Item> KINETIC_OUTPUT_HATCHES = TagKey.create(Registries.ITEM,
            CTPP.id("kinetic_output_hatches"));

    private ItemTags() {}

    public static void init(RegistrateItemTagsProvider provider) {
        provider.addTag(CustomTags.TOOLBOXES).add(Arrays.stream(CTPPBlocks.TOOLBOXES)
                .map(entry -> entry.get().asItem())
                .toArray(Item[]::new));
        addHatches(provider, KINETIC_INPUT_HATCHES, CTPPMachines.KINETIC_INPUT_BOX);
        addHatches(provider, KINETIC_OUTPUT_HATCHES, CTPPMachines.KINETIC_OUTPUT_BOX);
    }

    private static void addHatches(RegistrateItemTagsProvider provider, TagKey<Item> tag, MachineDefinition[] hatches) {
        var entries = provider.addTag(tag);
        Arrays.stream(hatches).filter(Objects::nonNull).map(MachineDefinition::getItem).forEach(entries::add);
    }
}
