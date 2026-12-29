package dev.xhyrom.brigo.version.v1_6_4;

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
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.gui.GuiPlayerInfo;
import net.minecraft.client.multiplayer.NetClientHandler;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.scoreboard.ScoreObjectiveCriteria;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.EnumMovingObjectType;
import net.minecraft.util.MovingObjectPosition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Minecraft 1.6.4 implementation of the pure {@link SuggestionDataProvider}
 * contract. Contains the client-side game data lookups formerly embedded in
 * the argument types and client suggestion provider.
 *
 * <p>1.6.4 has no recipe registry, advancements, particle command or
 * {@code CommandResultStats}; those lookups return empty lists. Items, blocks,
 * effects and enchantments use numeric IDs in 1.6.4 command syntax, while
 * selector/team/slot options reflect the 1.6.4 feature set.</p>
 */
public final class SuggestionDataProviderImpl implements SuggestionDataProvider {
    private final NetClientHandler connection;
    private final Minecraft mc;

    public SuggestionDataProviderImpl(NetClientHandler connection, Minecraft mc) {
        this.connection = connection;
        this.mc = mc;
    }

    @Override
    public Collection<String> getPlayerNames() {
        try {
            List<String> list = new ArrayList<>();

            if (this.connection != null) {
                List<?> playerInfos = this.connection.playerInfoList;
                if (playerInfos != null) {
                    for (Object entry : playerInfos) {
                        if (!(entry instanceof GuiPlayerInfo)) continue;
                        String name = ((GuiPlayerInfo) entry).name;
                        if (name != null && !list.contains(name)) {
                            list.add(name);
                        }
                    }
                }
            }

            if (this.mc != null && this.mc.thePlayer != null) {
                String ownName = this.mc.thePlayer.getCommandSenderName();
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
                return toStrings(this.mc.theWorld.getScoreboard().getObjectiveNames());
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getScoreboardTeams() {
        try {
            if (this.mc != null && this.mc.theWorld != null) {
                // func_96531_f returns the team name set in 1.6.4.
                return toStrings(this.mc.theWorld.getScoreboard().func_96531_f());
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getRecipes() {
        // Minecraft 1.6.4 has no recipe registry or /recipe command; recipe
        // names only became addressable in 1.12.2.
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getAdvancements() {
        // Minecraft 1.6.4 has no advancements or /advancement command.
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
                    return getItemIds();
                case BLOCK:
                    return getBlockIds();
                case EFFECT:
                    // 1.6.4 /effect takes a numeric potion ID; potionTypes is
                    // indexed by that ID.
                    return getPotionIds();
                case ENCHANTMENT:
                    // 1.6.4 /enchant takes a numeric enchantment ID.
                    return getEnchantmentIds();
                case SOUND:
                    return getSoundNames();
                case ENTITY:
                    // 1.6.4 reports string entity names such as "Zombie".
                    return getEntityNames();
                case PARTICLE:
                    // EnumParticleTypes and /particle arrived in Minecraft 1.8.
                    return Collections.emptyList();
                default:
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    private static Collection<String> getItemIds() {
        List<String> ids = new ArrayList<>();
        Item[] items = Item.itemsList;
        if (items == null) return ids;
        for (int i = 0; i < items.length; i++) {
            if (items[i] != null) ids.add(String.valueOf(i));
        }
        return ids;
    }

    private static Collection<String> getBlockIds() {
        List<String> ids = new ArrayList<>();
        Block[] blocks = Block.blocksList;
        if (blocks == null) return ids;
        for (int i = 0; i < blocks.length; i++) {
            if (blocks[i] != null) ids.add(String.valueOf(i));
        }
        return ids;
    }

    private static Collection<String> getPotionIds() {
        List<String> ids = new ArrayList<>();
        for (Potion potion : Potion.potionTypes) {
            if (potion == null) continue;
            String id = String.valueOf(potion.id);
            if (!ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    private static Collection<String> getEnchantmentIds() {
        List<String> ids = new ArrayList<>();
        for (Enchantment enchantment : Enchantment.enchantmentsList) {
            if (enchantment == null) continue;
            String id = String.valueOf(enchantment.effectId);
            if (!ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    private static Collection<String> getEntityNames() {
        List<String> names = new ArrayList<>();
        // 1.6.4 keeps the entity name map private and only exposes ID lookups.
        for (int id = 0; id < 4096; id++) {
            String name = EntityList.getStringFromID(id);
            if (name != null && !names.contains(name)) names.add(name);
        }
        return names;
    }

    private Collection<String> getSoundNames() {
        if (this.mc == null) return Collections.emptyList();
        try {
            SoundManager handler = this.mc.sndManager;
            if (handler instanceof SoundHandlerExtras) {
                Collection<String> names = ((SoundHandlerExtras) handler).brigo$soundNames();
                return names == null ? Collections.<String>emptyList() : names;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    private static Collection<String> toStrings(Collection<?> keys) {
        if (keys == null) return Collections.emptyList();

        List<String> names = new ArrayList<>(keys.size());
        for (Object key : keys) {
            if (key != null) names.add(key.toString());
        }
        return names;
    }

    @Override
    public Collection<String> getScoreboardDisplaySlots() {
        // 1.6.4 only exposes the three vanilla display slots.
        try {
            List<String> slots = new ArrayList<>();
            for (int i = 0; i <= 2; i++) {
                String slot = Scoreboard.getObjectiveDisplaySlot(i);
                if (slot != null) slots.add(slot);
            }
            return slots;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getScoreCriteria() {
        try {
            return new ArrayList<>(ScoreObjectiveCriteria.field_96643_a.keySet());
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getStatTypes() {
        // CommandResultStats and /stats arrived in Minecraft 1.8.
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getSoundCategories() {
        // Sound categories and the /playsound source argument arrived in 1.9.
        return Collections.emptyList();
    }

    @Override
    public Collection<String> getTeamOptionValues(String option) {
        if (option == null) return Collections.emptyList();

        String name = option.toLowerCase(Locale.ROOT);
        try {
            switch (name) {
                case "color":
                    return new ArrayList<>(EnumChatFormatting.func_96296_a(true, false));
                case "friendlyfire":
                case "seefriendlyinvisibles":
                    return Arrays.asList("true", "false");
                default:
                    // 1.6.4 only has color/friendlyfire/seeFriendlyInvisibles.
                    return Collections.emptyList();
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public Collection<String> getEntitySelectorOptions() {
        // 1.6.4 PlayerSelector only implements the original coordinate/range/
        // level/count/mode/team/name options (no dx/dy/dz, rotations, type or tag).
        return Arrays.asList(
                "x", "y", "z", "r", "rm", "l", "lm", "c", "m", "team", "name"
        );
    }

    @Override
    public Collection<String> getEntitySelectorShorthands() {
        // 1.6.4 PlayerSelector only handles @p, @a and @r (no @e or @s).
        return Arrays.asList("@a", "@p", "@r");
    }

    @Override
    public Collection<String> getEntitySelectorGameModes() {
        // Spectator mode was introduced in 1.8.
        return Arrays.asList("survival", "creative", "adventure");
    }

    @Override
    public Collection<String> getTeamOptions() {
        // 1.6.4 has no nametagVisibility/deathMessageVisibility/collisionRule.
        return Arrays.asList("color", "friendlyfire", "seeFriendlyInvisibles");
    }

    @Override
    public Collection<String> getItemSlots(boolean block) {
        // 1.6.4 has no /replaceitem, but keep the same legacy slot names as
        // 1.7.10 if the shared slot argument is used.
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
            if (this.mc == null || this.mc.theWorld == null || rule == null) return false;
            if (!this.mc.theWorld.getGameRules().hasRule(rule)) return false;
            String value = this.mc.theWorld.getGameRules().getGameRuleStringValue(rule);
            // 1.6.4 GameRules only has string values; boolean rules store
            // "true"/"false" without a ValueType metadata flag.
            return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public BlockCoordinates getTargetedBlock() {
        try {
            if (this.mc != null && this.mc.objectMouseOver != null &&
                    this.mc.objectMouseOver.typeOfHit == EnumMovingObjectType.TILE) {
                MovingObjectPosition hit = this.mc.objectMouseOver;
                return new BlockCoordinates(hit.blockX, hit.blockY, hit.blockZ);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
