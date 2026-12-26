package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Lists;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class ItemSlotArgumentType extends BrigoArgumentType {
    private static final ItemSlotArgumentType INSTANCE = new ItemSlotArgumentType();
    private static final Collection<String> SLOTS = createSlots();

    private ItemSlotArgumentType() {
    }

    public static ItemSlotArgumentType itemSlot() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return SLOTS;
    }

    private static Collection<String> createSlots() {
        List<String> slots = Lists.newArrayList();
        slots.addAll(Arrays.asList(
                "slot.weapon", "slot.weapon.mainhand", "slot.weapon.offhand",
                "slot.armor.head", "slot.armor.chest", "slot.armor.legs", "slot.armor.feet",
                "slot.horse.saddle", "slot.horse.armor", "slot.horse.chest", "slot.horse"
        ));
        addRange(slots, "slot.hotbar.", 0, 8);
        addRange(slots, "slot.inventory.", 0, 26);
        addRange(slots, "slot.enderchest.", 0, 26);
        addRange(slots, "slot.container.", 0, 53);
        addRange(slots, "slot.horse.", 0, 14);
        addRange(slots, "slot.villager.", 0, 7);
        return Collections.unmodifiableList(slots);
    }

    private static void addRange(List<String> slots, String prefix, int min, int max) {
        for (int i = min; i <= max; i++) {
            slots.add(prefix + i);
        }
    }
}
