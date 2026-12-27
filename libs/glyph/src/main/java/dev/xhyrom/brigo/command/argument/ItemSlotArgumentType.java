package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Lists;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class ItemSlotArgumentType extends BrigoArgumentType {
    private static final ItemSlotArgumentType INSTANCE = new ItemSlotArgumentType();
    private static final Collection<String> BLOCK_SLOTS;
    private static final Collection<String> ENTITY_SLOTS;

    static {
        List<String> blockSlots = Lists.newArrayList();
        addRange(blockSlots, "slot.container.", 0, 53);
        BLOCK_SLOTS = Collections.unmodifiableList(blockSlots);

        List<String> entitySlots = Lists.newArrayList();
        entitySlots.addAll(Arrays.asList(
                "slot.weapon", "slot.weapon.mainhand", "slot.weapon.offhand",
                "slot.armor.head", "slot.armor.chest", "slot.armor.legs", "slot.armor.feet",
                "slot.horse", "slot.horse.saddle", "slot.horse.armor", "slot.horse.chest"
        ));
        addRange(entitySlots, "slot.hotbar.", 0, 8);
        addRange(entitySlots, "slot.inventory.", 0, 26);
        addRange(entitySlots, "slot.enderchest.", 0, 26);
        addRange(entitySlots, "slot.horse.", 0, 14);
        addRange(entitySlots, "slot.villager.", 0, 7);
        ENTITY_SLOTS = Collections.unmodifiableList(entitySlots);
    }

    private ItemSlotArgumentType() {
    }

    public static ItemSlotArgumentType itemSlot() {
        return INSTANCE;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        boolean block = false;
        for (ParsedCommandNode<S> node : context.getNodes()) {
            String name = node.getNode().getName();
            if ("block".equals(name)) block = true;
        }

        suggest(builder, slotsFor(context.getSource(), block));
        return builder.buildFuture();
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return slotsFor(source, false);
    }

    private static Collection<String> slotsFor(Object source, boolean block) {
        if (source instanceof SuggestionDataProvider) {
            Collection<String> values = ((SuggestionDataProvider) source).getItemSlots(block);
            if (values != null && !values.isEmpty()) {
                return values;
            }
        }
        return block ? BLOCK_SLOTS : ENTITY_SLOTS;
    }

    private static void addRange(List<String> slots, String prefix, int min, int max) {
        for (int i = min; i <= max; i++) {
            slots.add(prefix + i);
        }
    }
}
