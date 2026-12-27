package dev.xhyrom.brigo;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.command.argument.AdvancementArgumentType;
import dev.xhyrom.brigo.command.argument.BlockArgumentType;
import dev.xhyrom.brigo.command.argument.CommandNameArgumentType;
import dev.xhyrom.brigo.command.argument.CoordinateArgumentType;
import dev.xhyrom.brigo.command.argument.EffectArgumentType;
import dev.xhyrom.brigo.command.argument.EnchantmentArgumentType;
import dev.xhyrom.brigo.command.argument.EntityArgumentType;
import dev.xhyrom.brigo.command.argument.GameRuleArgumentType;
import dev.xhyrom.brigo.command.argument.GameRuleValueArgumentType;
import dev.xhyrom.brigo.command.argument.ItemArgumentType;
import dev.xhyrom.brigo.command.argument.ItemSlotArgumentType;
import dev.xhyrom.brigo.command.argument.ObjectiveArgumentType;
import dev.xhyrom.brigo.command.argument.ParticleArgumentType;
import dev.xhyrom.brigo.command.argument.PlayerArgumentType;
import dev.xhyrom.brigo.command.argument.RecipeArgumentType;
import dev.xhyrom.brigo.command.argument.ScoreCriteriaArgumentType;
import dev.xhyrom.brigo.command.argument.ScoreboardSlotArgumentType;
import dev.xhyrom.brigo.command.argument.SoundArgumentType;
import dev.xhyrom.brigo.command.argument.SoundCategoryArgumentType;
import dev.xhyrom.brigo.command.argument.StatTypeArgumentType;
import dev.xhyrom.brigo.command.argument.TeamArgumentType;
import dev.xhyrom.brigo.command.argument.TeamOptionArgumentType;
import dev.xhyrom.brigo.command.argument.TeamOptionValueArgumentType;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArgumentSuggestionTest {
    private static List<String> complete(CommandDispatcher<ISuggestionProvider> dispatcher,
                                         String input,
                                         ISuggestionProvider provider) throws Exception {
        Suggestions suggestions = dispatcher
                .getCompletionSuggestions(dispatcher.parse(input, provider), input.length())
                .get(2, TimeUnit.SECONDS);
        return suggestions.getList().stream()
                .map(Suggestion::getText)
                .collect(Collectors.toList());
    }

    private static CommandDispatcher<ISuggestionProvider> dispatcher() {
        return new CommandDispatcher<>();
    }

    private static void register(CommandDispatcher<ISuggestionProvider> dispatcher,
                                 LiteralArgumentBuilder<ISuggestionProvider> literal) {
        dispatcher.register(literal);
    }

    @Test
    void suggestsCommandNamesGameRulesAndRegistryIds() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("cmd")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "name", CommandNameArgumentType.command())));

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("rule")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "rule", GameRuleArgumentType.gameRule())));

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("gamerule")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "rule", GameRuleArgumentType.gameRule())
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", GameRuleValueArgumentType.gameRuleValue()))));

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("reg")
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("item")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", ItemArgumentType.item())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("block")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", BlockArgumentType.block())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("effect")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", EffectArgumentType.effect())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("enchantment")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", EnchantmentArgumentType.enchantment())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("sound")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", SoundArgumentType.sound())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("particle")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", ParticleArgumentType.particle()))));

        List<String> commandNames = complete(dispatcher, "cmd ", provider);
        assertTrue(commandNames.contains("give"));
        assertTrue(commandNames.contains("tp"));

        List<String> gameRules = complete(dispatcher, "rule ", provider);
        assertTrue(gameRules.contains("doDaylightCycle"));
        assertTrue(gameRules.contains("randomTickSpeed"));

        List<String> booleanValues = complete(dispatcher, "gamerule doDaylightCycle ", provider);
        assertTrue(booleanValues.containsAll(Arrays.asList("true", "false")));
        assertEquals(2, booleanValues.size());

        provider.serverSuggestion = "3";
        List<String> serverValues = complete(dispatcher, "gamerule randomTickSpeed ", provider);
        assertEquals(Collections.singletonList("3"), serverValues);
        assertEquals(1, provider.serverRequests);

        assertEquals(Collections.singletonList("minecraft:stone"),
                complete(dispatcher, "reg item sto", provider));
        assertTrue(complete(dispatcher, "reg item ", provider).contains("minecraft:diamond_sword"));
        assertTrue(complete(dispatcher, "reg block ", provider).contains("minecraft:stone"));
        assertTrue(complete(dispatcher, "reg effect ", provider).contains("minecraft:speed"));
        assertTrue(complete(dispatcher, "reg enchantment ", provider).contains("minecraft:sharpness"));
        assertTrue(complete(dispatcher, "reg sound ", provider).contains("minecraft:entity.player.levelup"));
        assertTrue(complete(dispatcher, "reg particle ", provider).contains("explode"));

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("advancement")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "advancement", AdvancementArgumentType.advancement())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("recipe")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "recipe", RecipeArgumentType.recipe())));
        assertTrue(complete(dispatcher, "advancement ", provider).contains("minecraft:story/root"));
        assertTrue(complete(dispatcher, "recipe ", provider).contains("minecraft:stick"));
    }

    @Test
    void suggestsScoresTeamsAndGameData() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();

        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("objective")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "objective", ObjectiveArgumentType.objective())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("team")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "team", TeamArgumentType.team())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("criteria")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "criteria", ScoreCriteriaArgumentType.scoreCriteria())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("slot")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "slot", ScoreboardSlotArgumentType.scoreboardSlot())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("stat")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "stat", StatTypeArgumentType.statType())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("sound")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "category", SoundCategoryArgumentType.soundCategory())));

        assertTrue(complete(dispatcher, "objective ", provider).contains("localObjective"));
        assertTrue(complete(dispatcher, "team ", provider).contains("redTeam"));
        assertTrue(complete(dispatcher, "criteria ", provider).contains("dummy"));
        assertTrue(complete(dispatcher, "slot ", provider).contains("sidebar"));
        assertTrue(complete(dispatcher, "stat ", provider).contains("AffectedBlocks"));
        assertTrue(complete(dispatcher, "sound ", provider).contains("master"));
    }

    @Test
    void objectiveFallsBackToLocalDataAndUsesServerWhenAvailable() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("scoreboard")
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("objectives")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "objective", ObjectiveArgumentType.objective()))));

        provider.serverSuggestion = null;
        assertEquals(Collections.singletonList("localObjective"),
                complete(dispatcher, "scoreboard objectives ", provider));
        assertEquals(1, provider.serverRequests);

        provider.serverSuggestion = "remoteObjective";
        assertEquals(Collections.singletonList("remoteObjective"),
                complete(dispatcher, "scoreboard objectives ", provider));
        assertEquals(2, provider.serverRequests);
    }

    @Test
    void advancementFallsBackToServerWhenNoLocalAdvancements() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("achievement")
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("give")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "advancement", AdvancementArgumentType.advancement()))));

        // Local data is used when present without asking the server.
        assertEquals(Collections.singletonList("minecraft:story/root"),
                complete(dispatcher, "achievement give ", provider));
        assertEquals(0, provider.serverRequests);

        // Pre-1.12 versions have no local advancements; use server suggestions.
        provider.advancements = Collections.emptyList();
        provider.serverSuggestion = "legacyAchievement";
        assertEquals(Collections.singletonList("legacyAchievement"),
                complete(dispatcher, "achievement give ", provider));
        assertEquals(1, provider.serverRequests);

        // An empty server response still resolves without throwing.
        provider.serverSuggestion = null;
        assertEquals(Collections.emptyList(),
                complete(dispatcher, "achievement give ", provider));
        assertEquals(2, provider.serverRequests);
    }

    @Test
    void suggestsItemSlotsBasedOnCommandContext() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("replaceitem")
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("block")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "slot", ItemSlotArgumentType.itemSlot())))
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("entity")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "slot", ItemSlotArgumentType.itemSlot()))));

        List<String> blockSlots = complete(dispatcher, "replaceitem block ", provider);
        assertTrue(blockSlots.contains("slot.container.0"));
        assertTrue(blockSlots.contains("slot.container.53"));
        assertFalse(blockSlots.contains("slot.hotbar.0"));

        List<String> entitySlots = complete(dispatcher, "replaceitem entity ", provider);
        assertTrue(entitySlots.contains("slot.hotbar.0"));
        assertTrue(entitySlots.contains("slot.weapon.mainhand"));
        assertTrue(entitySlots.contains("slot.villager.7"));
        assertFalse(entitySlots.contains("slot.container.0"));
    }

    @Test
    void suggestsEntitySelectorOptionsAndValues() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("kill")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "targets", EntityArgumentType.entity())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("tp")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "targets", PlayerArgumentType.player())));

        List<String> options = complete(dispatcher, "kill @e[", provider);
        assertTrue(options.contains("@e[]"));
        assertTrue(options.contains("@e[x="));
        assertTrue(options.contains("@e[type="));

        List<String> typeValues = complete(dispatcher, "kill @e[type=zombie", provider);
        assertTrue(typeValues.contains("@e[type=zombie]"));
        assertTrue(typeValues.contains("@e[type=zombie,"));

        assertTrue(complete(dispatcher, "kill @e[name=Ali", provider).contains("@e[name=Alice"));
        assertTrue(complete(dispatcher, "kill @e[team=red", provider).contains("@e[team=redTeam"));
        assertTrue(complete(dispatcher, "kill @e[m=cre", provider).contains("@e[m=creative"));

        List<String> baselineShorthands = complete(dispatcher, "kill @", provider);
        assertTrue(baselineShorthands.contains("@a"));
        assertTrue(baselineShorthands.contains("@e"));
        assertFalse(baselineShorthands.contains("@s"));

        List<String> defaultGameModes = complete(dispatcher, "kill @e[m=", provider);
        assertTrue(defaultGameModes.contains("@e[m=creative"));
        assertTrue(defaultGameModes.contains("@e[m=spectator"));

        assertTrue(complete(dispatcher, "tp @a", provider).contains("@a["));
    }

    @Test
    void letsProvidersNarrowSelectorTeamAndItemSlotSuggestions() throws Exception {
        FakeProvider provider = new FakeProvider();
        provider.legacy = true;
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("kill")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "targets", EntityArgumentType.entity())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("tp")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "targets", PlayerArgumentType.player())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("team")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "option", TeamOptionArgumentType.teamOption())));
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("replaceitem")
                .then(LiteralArgumentBuilder.<ISuggestionProvider>literal("entity")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "selector", EntityArgumentType.entity())
                                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                        "slot", ItemSlotArgumentType.itemSlot())))));

        List<String> entityShorthands = complete(dispatcher, "kill @", provider);
        assertTrue(entityShorthands.contains("@a"));
        assertTrue(entityShorthands.contains("@p"));
        assertTrue(entityShorthands.contains("@r"));
        assertTrue(entityShorthands.contains("@e"));
        assertFalse(entityShorthands.contains("@s"));

        List<String> playerShorthands = complete(dispatcher, "tp @", provider);
        assertTrue(playerShorthands.contains("@a"));
        assertFalse(playerShorthands.contains("@e"));
        assertFalse(playerShorthands.contains("@s"));

        List<String> selectorOptions = complete(dispatcher, "kill @e[", provider);
        assertTrue(selectorOptions.contains("@e[type="));
        assertFalse(selectorOptions.contains("@e[tag="));

        List<String> gameModes = complete(dispatcher, "kill @e[m=", provider);
        assertTrue(gameModes.contains("@e[m=creative"));
        assertFalse(gameModes.contains("@e[m=spectator"));

        List<String> teamOptions = complete(dispatcher, "team ", provider);
        assertTrue(teamOptions.contains("color"));
        assertFalse(teamOptions.contains("collisionRule"));

        List<String> slots = complete(dispatcher, "replaceitem entity @e[type=zombie] ", provider);
        assertTrue(slots.contains("slot.weapon"));
        assertFalse(slots.contains("slot.weapon.mainhand"));
        assertFalse(slots.contains("slot.weapon.offhand"));
    }

    @Test
    void suggestsCoordinateTargetValuesAndTildeWithoutTarget() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("tp")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "x", CoordinateArgumentType.coordinate())
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "y", CoordinateArgumentType.coordinate())
                                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                        "z", CoordinateArgumentType.coordinate())))));

        assertEquals(Collections.singletonList("10"), complete(dispatcher, "tp ", provider));
        assertEquals(Collections.singletonList("64"), complete(dispatcher, "tp 10 ", provider));
        assertEquals(Collections.singletonList("-5"), complete(dispatcher, "tp 10 64 ", provider));

        provider.targetedBlock = null;
        assertEquals(Collections.singletonList("~"), complete(dispatcher, "tp ", provider));
        assertEquals(Collections.singletonList("~"), complete(dispatcher, "tp 1 ", provider));
    }

    @Test
    void suggestsTeamOptionValuesFromProvider() throws Exception {
        FakeProvider provider = new FakeProvider();
        CommandDispatcher<ISuggestionProvider> dispatcher = dispatcher();
        dispatcher.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("team")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                        "option", TeamOptionArgumentType.teamOption())
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "value", TeamOptionValueArgumentType.teamOptionValue()))));

        List<String> colors = complete(dispatcher, "team color ", provider);
        assertTrue(colors.containsAll(Arrays.asList("red", "blue")));
        assertEquals(2, colors.size());
        List<String> friendlyFire = complete(dispatcher, "team friendlyfire ", provider);
        assertTrue(friendlyFire.containsAll(Arrays.asList("true", "false")));
        assertEquals(2, friendlyFire.size());
        assertTrue(complete(dispatcher, "team c", provider).contains("color"));
    }

    @Test
    void emptyAndAbsentProviderDataProducesNoSuggestions() {
        assertDoesNotThrow(() -> {
            for (ISuggestionProvider provider : Arrays.asList(new EmptyProvider(), new NullProvider())) {
                CommandDispatcher<ISuggestionProvider> d = new CommandDispatcher<>();
                // Distinct literals avoid Brigadier's duplicate-child merge.
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("cmd")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "name", CommandNameArgumentType.command())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("rule")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "rule", GameRuleArgumentType.gameRule())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("item")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "item", ItemArgumentType.item())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("entity")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "entity", EntityArgumentType.entity())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("player")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "player", PlayerArgumentType.player())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("team")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "team", TeamArgumentType.team())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("teamoption")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "option", TeamOptionArgumentType.teamOption())
                                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                        "value", TeamOptionValueArgumentType.teamOptionValue()))));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("objective")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "objective", ObjectiveArgumentType.objective())));
                d.register(LiteralArgumentBuilder.<ISuggestionProvider>literal("gamerule")
                        .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                "rule", GameRuleArgumentType.gameRule())
                                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(
                                        "value", GameRuleValueArgumentType.gameRuleValue()))));

                assertEquals(Collections.emptyList(), complete(d, "cmd ", provider));
                assertEquals(Collections.emptyList(), complete(d, "rule ", provider));
                assertEquals(Collections.emptyList(), complete(d, "item ", provider));
                assertEquals(Collections.emptyList(), complete(d, "team ", provider));
                assertEquals(Collections.emptyList(), complete(d, "objective ", provider));
                assertEquals(Collections.emptyList(), complete(d, "teamoption color ", provider));
                assertEquals(Collections.emptyList(), complete(d, "gamerule randomTickSpeed ", provider));

                List<String> entitySuggestions = complete(d, "entity ", provider);
                // Entity arguments still offer their static selector shorthands.
                assertTrue(entitySuggestions.contains("@e"));
                assertFalse(entitySuggestions.contains("Alice"));
                List<String> playerSuggestions = complete(d, "player ", provider);
                assertFalse(playerSuggestions.contains("Alice"));
                assertTrue(playerSuggestions.contains("@a"));
            }
        });
    }

    private static final class EmptyProvider implements ISuggestionProvider {
        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer(
                CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
            return suggestionsBuilder.buildFuture();
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer() {
            return Suggestions.empty();
        }
    }

    private static final class NullProvider implements ISuggestionProvider {
        @Override
        public Collection<String> getPlayerNames() {
            return null;
        }

        @Override
        public Collection<String> getScoreboardObjectives() {
            return null;
        }

        @Override
        public Collection<String> getScoreboardTeams() {
            return null;
        }

        @Override
        public Collection<String> getRecipes() {
            return null;
        }

        @Override
        public Collection<String> getAdvancements() {
            return null;
        }

        @Override
        public Collection<String> getCommandNames() {
            return null;
        }

        @Override
        public Collection<String> getGameRules() {
            return null;
        }

        @Override
        public Collection<String> getRegistryValues(RegistryKind kind) {
            return null;
        }

        @Override
        public Collection<String> getScoreboardDisplaySlots() {
            return null;
        }

        @Override
        public Collection<String> getScoreCriteria() {
            return null;
        }

        @Override
        public Collection<String> getStatTypes() {
            return null;
        }

        @Override
        public Collection<String> getSoundCategories() {
            return null;
        }

        @Override
        public Collection<String> getTeamOptionValues(String option) {
            return null;
        }

        @Override
        public boolean isBooleanGameRule(String rule) {
            return false;
        }

        @Override
        public BlockCoordinates getTargetedBlock() {
            return null;
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer(
                CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
            return null;
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer() {
            return null;
        }
    }

    private static final class FakeProvider implements ISuggestionProvider {
        private String serverSuggestion;
        private int serverRequests;
        private boolean legacy;
        private Collection<String> advancements = Collections.singletonList("minecraft:story/root");
        private BlockCoordinates targetedBlock = new BlockCoordinates(10, 64, -5);

        @Override
        public Collection<String> getPlayerNames() {
            return Arrays.asList("Alice", "Bob");
        }

        @Override
        public Collection<String> getScoreboardObjectives() {
            return Collections.singletonList("localObjective");
        }

        @Override
        public Collection<String> getScoreboardTeams() {
            return Collections.singletonList("redTeam");
        }

        @Override
        public Collection<String> getRecipes() {
            return Collections.singletonList("minecraft:stick");
        }

        @Override
        public Collection<String> getAdvancements() {
            return advancements;
        }

        @Override
        public Collection<String> getCommandNames() {
            return Arrays.asList("give", "tp");
        }

        @Override
        public Collection<String> getGameRules() {
            return Arrays.asList("doDaylightCycle", "randomTickSpeed");
        }

        @Override
        public Collection<String> getRegistryValues(RegistryKind kind) {
            Map<RegistryKind, Collection<String>> values = new EnumMap<>(RegistryKind.class);
            values.put(RegistryKind.ITEM, Arrays.asList("minecraft:stone", "minecraft:diamond_sword"));
            values.put(RegistryKind.BLOCK, Collections.singletonList("minecraft:stone"));
            values.put(RegistryKind.EFFECT, Collections.singletonList("minecraft:speed"));
            values.put(RegistryKind.ENCHANTMENT, Collections.singletonList("minecraft:sharpness"));
            values.put(RegistryKind.SOUND, Collections.singletonList("minecraft:entity.player.levelup"));
            values.put(RegistryKind.ENTITY, Collections.singletonList("zombie"));
            values.put(RegistryKind.PARTICLE, Collections.singletonList("explode"));
            return values.getOrDefault(kind, Collections.emptyList());
        }

        @Override
        public Collection<String> getScoreboardDisplaySlots() {
            return Collections.singletonList("sidebar");
        }

        @Override
        public Collection<String> getScoreCriteria() {
            return Collections.singletonList("dummy");
        }

        @Override
        public Collection<String> getStatTypes() {
            return Collections.singletonList("AffectedBlocks");
        }

        @Override
        public Collection<String> getSoundCategories() {
            return Collections.singletonList("master");
        }

        @Override
        public Collection<String> getTeamOptionValues(String option) {
            Map<String, Collection<String>> values = new HashMap<>();
            values.put("color", Arrays.asList("red", "blue"));
            values.put("friendlyfire", Arrays.asList("true", "false"));
            return values.getOrDefault(option, Collections.emptyList());
        }

        @Override
        public Collection<String> getEntitySelectorOptions() {
            if (!legacy) return Collections.emptyList();
            return Arrays.asList("x", "y", "z", "r", "rm", "rx", "rxm", "ry", "rym",
                    "dx", "dy", "dz", "l", "lm", "c", "m", "team", "name", "type");
        }

        @Override
        public Collection<String> getEntitySelectorShorthands() {
            if (!legacy) return Collections.emptyList();
            return Arrays.asList("@a", "@p", "@r", "@e");
        }

        @Override
        public Collection<String> getEntitySelectorGameModes() {
            if (!legacy) return Collections.emptyList();
            return Arrays.asList("survival", "creative", "adventure");
        }

        @Override
        public Collection<String> getTeamOptions() {
            if (!legacy) return Collections.emptyList();
            return Arrays.asList("color", "friendlyfire", "seeFriendlyInvisibles",
                    "nametagVisibility", "deathMessageVisibility");
        }

        @Override
        public Collection<String> getItemSlots(boolean block) {
            if (!legacy) return Collections.emptyList();
            return block
                    ? Collections.singletonList("slot.container.0")
                    : Arrays.asList("slot.weapon", "slot.armor.head", "slot.hotbar.0");
        }

        @Override
        public boolean isBooleanGameRule(String rule) {
            return "doDaylightCycle".equals(rule);
        }

        @Override
        public BlockCoordinates getTargetedBlock() {
            return targetedBlock;
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer(
                CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
            serverRequests++;
            if (serverSuggestion == null) {
                return Suggestions.empty();
            }
            SuggestionsBuilder serverBuilder =
                    new SuggestionsBuilder(suggestionsBuilder.getInput(), suggestionsBuilder.getStart());
            serverBuilder.suggest(serverSuggestion);
            return serverBuilder.buildFuture();
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer() {
            return Suggestions.empty();
        }
    }
}
