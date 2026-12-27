package dev.xhyrom.brigo.version.v1_8_9;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.accessor.SoundHandlerExtras;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandResultStats;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.scoreboard.IScoreObjectiveCriteria;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Minecraft 1.8.9 implementation of the pure {@link SuggestionDataProvider}
 * contract. Contains the client-side game data lookups formerly embedded in
 * the argument types and client suggestion provider.
 */
public final class SuggestionDataProviderImpl implements SuggestionDataProvider {
    private final NetHandlerPlayClient connection;
    private final Minecraft mc;

    public SuggestionDataProviderImpl(NetHandlerPlayClient connection, Minecraft mc) {
        this.connection = connection;
        this.mc = mc;
    }

    @Override
    public Collection<String> getPlayerNames() {
        try {
            List<String> list = new ArrayList<>();

            if (this.connection != null && this.connection.getPlayerInfoMap() != null) {
                for (NetworkPlayerInfo networkPlayerInfo : this.connection.getPlayerInfoMap()) {
                    String name = networkPlayerInfo.getGameProfile().getName();
                    if (name != null && !list.contains(name)) {
                        list.add(name);
                    }
                }
            }

            if (this.mc != null && this.mc.thePlayer != null) {
                String ownName = this.mc.thePlayer.getName();
                if (ownName != null && !list.contains(ownName)) {
                    list.add(ownName);
                }
            }

            return list;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getScoreboardObjectives() {
        try {
            if (this.mc != null && this.mc.theWorld != null) {
                return this.mc.theWorld.getScoreboard().getObjectiveNames();
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getScoreboardTeams() {
        try {
            if (this.mc != null && this.mc.theWorld != null) {
                return this.mc.theWorld.getScoreboard().getTeamNames();
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getRecipes() {
        // Minecraft 1.8.9 has no recipe registry or /recipe command; recipe
        // names only became addressable in 1.12.2.
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getAdvancements() {
        // Minecraft 1.8.9 has no advancements or /advancement command.
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getCommandNames() {
        try {
            CommandDispatcher<ISuggestionProvider> dispatcher = BrigoRuntime.dispatcher();
            if (dispatcher != null) {
                RootCommandNode<ISuggestionProvider> root = dispatcher.getRoot();
                List<String> names = new ArrayList<>();
                for (CommandNode<ISuggestionProvider> child : root.getChildren()) {
                    String name = child.getName();
                    if (name != null && !name.isEmpty()) names.add(name);
                }
                return names;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getGameRules() {
        try {
            if (this.mc != null && this.mc.theWorld != null) {
                String[] rules = this.mc.theWorld.getGameRules().getRules();
                if (rules != null) return Arrays.asList(rules);
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getRegistryValues(RegistryKind kind) {
        if (kind == null) return Collections.emptyList();

        try {
            switch (kind) {
                case ITEM:
                    return toStrings(Item.itemRegistry.getKeys());
                case BLOCK:
                    return toStrings(Block.blockRegistry.getKeys());
                case EFFECT:
                    return toStrings(Potion.getPotionLocations());
                case ENCHANTMENT:
                    return toStrings(Enchantment.func_181077_c());
                case SOUND:
                    return getSoundNames();
                case ENTITY: {
                    // 1.8.9 still reports string entity names rather than
                    // ResourceLocation keys (the registry IDs arrived in 1.11).
                    List<String> names = EntityList.getEntityNameList();
                    return names == null ? Collections.<String>emptyList() : new ArrayList<>(names);
                }
                case PARTICLE: {
                    String[] names = EnumParticleTypes.getParticleNames();
                    return names == null ? Collections.<String>emptyList() : Arrays.asList(names);
                }
                default:
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    private Collection<String> getSoundNames() {
        if (this.mc == null) return Collections.emptyList();
        try {
            SoundHandler handler = this.mc.getSoundHandler();
            if (handler instanceof SoundHandlerExtras) {
                Collection<String> names = ((SoundHandlerExtras) handler).brigo$soundNames();
                return names == null ? Collections.<String>emptyList() : names;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    private static Collection<String> toStrings(Collection<ResourceLocation> keys) {
        if (keys == null) return Collections.emptyList();

        List<String> names = new ArrayList<>(keys.size());
        for (ResourceLocation key : keys) {
            if (key != null) names.add(key.toString());
        }
        return names;
    }

    @Override
    public Collection<String> getScoreboardDisplaySlots() {
        try {
            String[] slots = Scoreboard.getDisplaySlotStrings();
            return slots == null ? Collections.<String>emptyList() : Arrays.asList(slots);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getScoreCriteria() {
        try {
            return new ArrayList<>(IScoreObjectiveCriteria.INSTANCES.keySet());
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getStatTypes() {
        try {
            String[] names = CommandResultStats.Type.getTypeNames();
            return names == null ? Collections.<String>emptyList() : Arrays.asList(names);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getSoundCategories() {
        try {
            List<String> names = new ArrayList<>();
            for (SoundCategory category : SoundCategory.values()) {
                if (category != null && category.getCategoryName() != null) {
                    names.add(category.getCategoryName());
                }
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getTeamOptionValues(String option) {
        if (option == null) return Collections.emptyList();

        String name = option.toLowerCase(Locale.ROOT);
        try {
            switch (name) {
                case "color":
                    return EnumChatFormatting.getValidValues(true, false);
                case "friendlyfire":
                case "seefriendlyinvisibles":
                    return Arrays.asList("true", "false");
                case "nametagvisibility":
                case "deathmessagevisibility":
                    return Arrays.asList(Team.EnumVisible.func_178825_a());
                default:
                    // 1.8.9 has no Team.CollisionRule option.
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getEntitySelectorOptions() {
        // 1.8.9 has no selector tag option.
        return Arrays.asList(
                "x", "y", "z", "r", "rm", "rx", "rxm", "ry", "rym",
                "dx", "dy", "dz", "l", "lm", "c", "m", "team", "name", "type"
        );
    }

    @Override
    public Collection<String> getEntitySelectorShorthands() {
        // 1.8.9 PlayerSelector only accepts @p, @a, @r and @e (no @s).
        return Arrays.asList("@a", "@p", "@r", "@e");
    }

    @Override
    public Collection<String> getTeamOptions() {
        // 1.8.9 has no collisionRule team option.
        return Arrays.asList(
                "color", "friendlyfire", "seeFriendlyInvisibles",
                "nametagVisibility", "deathMessageVisibility"
        );
    }

    @Override
    public Collection<String> getItemSlots(boolean block) {
        List<String> slots = new ArrayList<>();
        if (block) {
            addRange(slots, "slot.container.", 0, 53);
            return slots;
        }

        slots.addAll(Arrays.asList(
                "slot.weapon",
                "slot.armor.head", "slot.armor.chest", "slot.armor.legs", "slot.armor.feet",
                "slot.horse", "slot.horse.saddle", "slot.horse.armor", "slot.horse.chest"
        ));
        addRange(slots, "slot.hotbar.", 0, 8);
        addRange(slots, "slot.inventory.", 0, 26);
        addRange(slots, "slot.enderchest.", 0, 26);
        addRange(slots, "slot.horse.", 0, 14);
        addRange(slots, "slot.villager.", 0, 7);
        return slots;
    }

    private static void addRange(List<String> slots, String prefix, int min, int max) {
        for (int i = min; i <= max; i++) {
            slots.add(prefix + i);
        }
    }

    @Override
    public boolean isBooleanGameRule(String rule) {
        try {
            return this.mc != null
                    && this.mc.theWorld != null
                    && rule != null
                    && this.mc.theWorld.getGameRules().areSameType(
                    rule, net.minecraft.world.GameRules.ValueType.BOOLEAN_VALUE);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public BlockCoordinates getTargetedBlock() {
        try {
            if (this.mc != null && this.mc.objectMouseOver != null &&
                    this.mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                BlockPos pos = this.mc.objectMouseOver.getBlockPos();
                if (pos != null) {
                    return new BlockCoordinates(pos.getX(), pos.getY(), pos.getZ());
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
