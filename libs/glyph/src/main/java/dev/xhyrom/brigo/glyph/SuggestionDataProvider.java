package dev.xhyrom.brigo.glyph;

import java.util.Collection;
import java.util.Collections;

/**
 * Pure contract exposing the game data needed by Brigo's local suggestion
 * argument types. Implementations live in the Minecraft version adapters.
 */
public interface SuggestionDataProvider {
    default Collection<String> getPlayerNames() {
        return Collections.emptyList();
    }

    default Collection<String> getScoreboardObjectives() {
        return Collections.emptyList();
    }

    default Collection<String> getScoreboardTeams() {
        return Collections.emptyList();
    }

    default Collection<String> getRecipes() {
        return Collections.emptyList();
    }

    default Collection<String> getAdvancements() {
        return Collections.emptyList();
    }

    default Collection<String> getCommandNames() {
        return Collections.emptyList();
    }

    default Collection<String> getGameRules() {
        return Collections.emptyList();
    }

    default Collection<String> getRegistryValues(RegistryKind kind) {
        return Collections.emptyList();
    }

    default Collection<String> getScoreboardDisplaySlots() {
        return Collections.emptyList();
    }

    default Collection<String> getScoreCriteria() {
        return Collections.emptyList();
    }

    default Collection<String> getStatTypes() {
        return Collections.emptyList();
    }

    default Collection<String> getSoundCategories() {
        return Collections.emptyList();
    }

    default Collection<String> getTeamOptionValues(String option) {
        return Collections.emptyList();
    }

    default boolean isBooleanGameRule(String rule) {
        return false;
    }

    default BlockCoordinates getTargetedBlock() {
        return null;
    }
}
