package dev.xhyrom.brigo.version.v1_12_2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import net.minecraft.advancements.Advancement;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancementManager;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandResultStats;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.potion.Potion;
import net.minecraft.scoreboard.IScoreCriteria;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Minecraft 1.12.2 implementation of the pure {@link SuggestionDataProvider}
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

            if (this.mc != null && this.mc.player != null) {
                String ownName = this.mc.player.getName();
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
            if (this.mc != null && this.mc.world != null) {
                return this.mc.world.getScoreboard().getObjectiveNames();
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getScoreboardTeams() {
        try {
            if (this.mc != null && this.mc.world != null) {
                return this.mc.world.getScoreboard().getTeamNames();
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getRecipes() {
        try {
            List<String> names = new ArrayList<>();
            for (ResourceLocation key : CraftingManager.REGISTRY.getKeys()) {
                if (key != null) names.add(key.toString());
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getAdvancements() {
        try {
            if (this.connection == null) return Collections.emptyList();

            ClientAdvancementManager manager = this.connection.getAdvancementManager();
            if (manager == null || manager.getAdvancementList() == null) {
                return Collections.emptyList();
            }

            List<String> names = new ArrayList<>();
            Iterable<Advancement> advancements = manager.getAdvancementList().getAdvancements();
            if (advancements != null) {
                for (Advancement advancement : advancements) {
                    if (advancement != null && advancement.getId() != null) {
                        names.add(advancement.getId().toString());
                    }
                }
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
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
            if (this.mc != null && this.mc.world != null) {
                String[] rules = this.mc.world.getGameRules().getRules();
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
                    return toStrings(Item.REGISTRY.getKeys());
                case BLOCK:
                    return toStrings(Block.REGISTRY.getKeys());
                case EFFECT:
                    return toStrings(Potion.REGISTRY.getKeys());
                case ENCHANTMENT:
                    return toStrings(Enchantment.REGISTRY.getKeys());
                case SOUND:
                    return toStrings(SoundEvent.REGISTRY.getKeys());
                case ENTITY:
                    return toStrings(EntityList.getEntityNameList());
                case PARTICLE: {
                    Collection<String> names = EnumParticleTypes.getParticleNames();
                    return names == null ? Collections.<String>emptyList() : new ArrayList<>(names);
                }
                default:
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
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
            return new ArrayList<>(IScoreCriteria.INSTANCES.keySet());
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
            Collection<String> names = SoundCategory.getSoundCategoryNames();
            return names == null ? Collections.<String>emptyList() : new ArrayList<>(names);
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
                    return TextFormatting.getValidValues(true, false);
                case "friendlyfire":
                case "seefriendlyinvisibles":
                    return Arrays.asList("true", "false");
                case "nametagvisibility":
                case "deathmessagevisibility":
                    return Arrays.asList(Team.EnumVisible.getNames());
                case "collisionrule":
                    return Arrays.asList(Team.CollisionRule.getNames());
                default:
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getEntitySelectorShorthands() {
        // 1.12 added @s (the executing entity) to EntitySelector.
        return Arrays.asList("@a", "@p", "@r", "@s", "@e");
    }

    @Override
    public boolean isBooleanGameRule(String rule) {
        try {
            return this.mc != null
                    && this.mc.world != null
                    && rule != null
                    && this.mc.world.getGameRules().areSameType(
                    rule, net.minecraft.world.GameRules.ValueType.BOOLEAN_VALUE);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public BlockCoordinates getTargetedBlock() {
        try {
            if (this.mc != null && this.mc.objectMouseOver != null &&
                    this.mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) {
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
