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

    /**
     * Entity selector option names accepted by this Minecraft version
     * (for example {@code tag} is unavailable in 1.8.9). Returning
     * {@code null} or empty falls back to the baseline option set.
     */
    default Collection<String> getEntitySelectorOptions() {
        return Collections.emptyList();
    }

    /**
     * Entity selector shorthands accepted by this Minecraft version (for
     * example {@code @s} is unavailable before 1.12). Returning {@code null}
     * or empty falls back to the baseline shorthand set.
     */
    default Collection<String> getEntitySelectorShorthands() {
        return Collections.emptyList();
    }

    /**
     * Entity selector game modes accepted by this Minecraft version (for
     * example {@code spectator} is unavailable in 1.7.10). Returning
     * {@code null} or empty falls back to the baseline game mode set.
     */
    default Collection<String> getEntitySelectorGameModes() {
        return Collections.emptyList();
    }

    /**
     * Scoreboard team option names accepted by this Minecraft version (for
     * example {@code collisionRule} is unavailable in 1.8.9). Returning
     * {@code null} or empty falls back to the baseline option set.
     */
    default Collection<String> getTeamOptions() {
        return Collections.emptyList();
    }

    /**
     * Replace-item slot suggestions for block or entity syntax. Returning
     * {@code null} or empty falls back to the baseline slot set.
     */
    default Collection<String> getItemSlots(boolean block) {
        return Collections.emptyList();
    }

    default boolean isBooleanGameRule(String rule) {
        return false;
    }

    default BlockCoordinates getTargetedBlock() {
        return null;
    }
}
