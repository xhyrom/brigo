package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Maps;
import com.mojang.brigadier.arguments.ArgumentType;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Central registry for Brigo's client-side command argument types.
 */
public final class BrigoArgumentTypes {
    private static final Map<String, Entry<?>> TYPES = Maps.newLinkedHashMap();
    private static final Map<String, String> ALIASES = Maps.newHashMap();

    static {
        register("coordinate", CoordinateArgumentType.class, CoordinateArgumentType::coordinate);
        register("player", PlayerArgumentType.class, PlayerArgumentType::player);
        register("entity", EntityArgumentType.class, EntityArgumentType::entity);
        register("entity_name", EntityNameArgumentType.class, EntityNameArgumentType::entityName);
        register("item", ItemArgumentType.class, ItemArgumentType::item);
        register("block", BlockArgumentType.class, BlockArgumentType::block);
        register("enchantment", EnchantmentArgumentType.class, EnchantmentArgumentType::enchantment);
        register("effect", EffectArgumentType.class, EffectArgumentType::effect);
        register("particle", ParticleArgumentType.class, ParticleArgumentType::particle);
        register("particle_mode", ParticleModeArgumentType.class, ParticleModeArgumentType::particleMode);
        register("sound", SoundArgumentType.class, SoundArgumentType::sound);
        register("sound_category", SoundCategoryArgumentType.class, SoundCategoryArgumentType::soundCategory);
        register("locate_feature", LocateFeatureArgumentType.class, LocateFeatureArgumentType::locateFeature);
        register("objective", ObjectiveArgumentType.class, ObjectiveArgumentType::objective);
        register("team", TeamArgumentType.class, TeamArgumentType::team);
        register("recipe", RecipeArgumentType.class, RecipeArgumentType::recipe);
        register("advancement", AdvancementArgumentType.class, AdvancementArgumentType::advancement);
        register("score_holder", ScoreHolderArgumentType.class, ScoreHolderArgumentType::scoreHolder);
        register("scoreboard_operation", ScoreboardOperationArgumentType.class, ScoreboardOperationArgumentType::operation);
        register("scoreboard_slot", ScoreboardSlotArgumentType.class, ScoreboardSlotArgumentType::scoreboardSlot);
        register("command_name", CommandNameArgumentType.class, CommandNameArgumentType::command);
        register("gamerule", GameRuleArgumentType.class, GameRuleArgumentType::gameRule);
        register("item_slot", ItemSlotArgumentType.class, ItemSlotArgumentType::itemSlot);
        register("fill_mode", FillModeArgumentType.class, FillModeArgumentType::fillMode);
        register("set_block_mode", SetBlockModeArgumentType.class, SetBlockModeArgumentType::setBlockMode);
        register("clone_mask_mode", CloneMaskArgumentType.class, CloneMaskArgumentType::cloneMask);
        register("clone_mode", CloneModeArgumentType.class, CloneModeArgumentType::cloneMode);
        register("compare_mode", CompareModeArgumentType.class, CompareModeArgumentType::compareMode);
        register("team_option", TeamOptionArgumentType.class, TeamOptionArgumentType::teamOption);
        register("scoreboard_criteria", ScoreCriteriaArgumentType.class, ScoreCriteriaArgumentType::scoreCriteria);
        register("stats_type", StatTypeArgumentType.class, StatTypeArgumentType::statType);

        // Aliases kept so older hand-written .commodore files keep working.
        alias("command", "command_name");
        alias("game_rule", "gamerule");
        alias("setblock_mode", "set_block_mode");
        alias("clone_mask", "clone_mask_mode");
        alias("score_criteria", "scoreboard_criteria");
        alias("stat_type", "stats_type");
    }

    private BrigoArgumentTypes() {
    }

    public static <T extends ArgumentType<?>> void register(String name, Class<T> type, Supplier<T> factory) {
        if (TYPES.containsKey(name)) {
            throw new IllegalArgumentException("Argument type '" + name + "' is already registered");
        }
        TYPES.put(name, new Entry<>(name, type, factory));
    }

    private static void alias(String alias, String target) {
        ALIASES.put(alias, target);
    }

    public static ArgumentType<?> get(String name) {
        String resolved = ALIASES.getOrDefault(name, name);
        Entry<?> entry = TYPES.get(resolved);
        return entry == null ? null : entry.factory.get();
    }

    public static Collection<Entry<?>> entries() {
        return Collections.unmodifiableCollection(TYPES.values());
    }

    public static final class Entry<T extends ArgumentType<?>> {
        private final String name;
        private final Class<T> type;
        private final Supplier<T> factory;

        private Entry(String name, Class<T> type, Supplier<T> factory) {
            this.name = name;
            this.type = type;
            this.factory = factory;
        }

        public String getName() {
            return this.name;
        }

        public Class<T> getType() {
            return this.type;
        }

        public Supplier<T> getFactory() {
            return this.factory;
        }
    }
}
