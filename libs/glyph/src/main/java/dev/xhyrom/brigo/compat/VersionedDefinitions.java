package dev.xhyrom.brigo.compat;

import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.command.serialization.BrigoArgumentTypeParser;
import dev.xhyrom.brigo.compat.mods.BaublesMod;
import dev.xhyrom.brigo.compat.mods.MinecraftMod;
import dev.xhyrom.brigo.compat.mods.ThaumcraftMod;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import me.lucko.commodore.file.BrigadierArgumentTypeParser;
import me.lucko.commodore.file.CommodoreFileReader;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Version-scoped catalog of command definitions.
 *
 * <p>The bundled definitions currently form the baseline Minecraft 1.12.2
 * catalog. Vanilla definitions are selected through a version scope and are
 * resolved by command literal; mod definitions are selected through the
 * {@code modLoaded} predicate and keep class-name compatibility for Baubles and
 * Thaumcraft.</p>
 */
public final class VersionedDefinitions {
    public static final String BASELINE_MINECRAFT_VERSION = "1.12.2";

    private static final TaggedLogger LOGGER = Logger.tag("brigo");
    private static final CommodoreFileReader COMMAND_READER = CommodoreFileReader.builder()
            .withArgumentTypeParser(BrigadierArgumentTypeParser.INSTANCE)
            .withArgumentTypeParser(BrigoArgumentTypeParser.INSTANCE)
            .build();

    private final String minecraftVersion;
    private final Map<String, LiteralCommandNode<ISuggestionProvider>> commandsByLiteral = new LinkedHashMap<>();
    private final Map<String, LiteralCommandNode<ISuggestionProvider>> commandsByClass = new HashMap<>();
    private final Set<String> commandNames = new TreeSet<>();

    private VersionedDefinitions(String minecraftVersion) {
        this.minecraftVersion = minecraftVersion;
    }

    public static VersionedDefinitions load(String minecraftVersion, Predicate<String> modLoaded) {
        String version = normalizeVersion(minecraftVersion);
        VersionedDefinitions definitions = new VersionedDefinitions(version);

        List<CompatMod> mods = new ArrayList<>();
        mods.add(new MinecraftMod());
        mods.add(new BaublesMod());
        mods.add(new ThaumcraftMod());

        for (CompatMod mod : mods) {
            definitions.registerMod(mod, version, modLoaded);
        }

        return definitions;
    }

    private void registerMod(CompatMod mod, String version, Predicate<String> modLoaded) {
        // "minecraft" is not reported as a loaded mod by every loader (notably
        // Forge), but its commands are always present.
        if (!"minecraft".equals(mod.identifier()) && !isModLoaded(modLoaded, mod.identifier())) {
            return;
        }

        LOGGER.info("Loading compatibility for mod: {} (Minecraft {})", mod.identifier(), version);

        Collection<String> commands = mod.commands();
        if (commands == null) return;

        for (String clazz : commands) {
            if (clazz == null || clazz.isEmpty()) continue;
            if (!scopeFor(mod, clazz).includes(version)) continue;

            String path = mod.identifier() + "/" + clazz + ".commodore";
            InputStream stream = VersionedDefinitions.class.getResourceAsStream("/assets/brigo/commands/" + path);

            if (stream == null) {
                LOGGER.warn("Missing compatibility definition: {}", path);
                continue;
            }

            try (InputStream in = stream) {
                LiteralCommandNode<ISuggestionProvider> command = COMMAND_READER.parse(in);

                if (command == null) {
                    LOGGER.warn("Empty compatibility definition: {}", path);
                    continue;
                }

                commandsByClass.put(clazz, command);
                commandsByLiteral.put(command.getLiteral().toLowerCase(Locale.ROOT), command);
                commandNames.add(command.getLiteral());

                Map<String, Collection<String>> modAliases = mod.aliases();
                Collection<String> aliases = modAliases == null ? null : modAliases.get(clazz);
                if (aliases != null) {
                    for (String alias : aliases) {
                        if (alias != null && !alias.isEmpty()) {
                            commandsByLiteral.put(alias.toLowerCase(Locale.ROOT), command);
                        }
                    }
                }

                LOGGER.debug("Registered compatibility command: {}", clazz);
            } catch (Exception e) {
                LOGGER.error("Failed to load compatibility for {} in mod {}", clazz, mod.identifier(), e);
            }
        }
    }

    private static boolean isModLoaded(Predicate<String> modLoaded, String modId) {
        if (modLoaded == null) return false;
        try {
            return modLoaded.test(modId);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Baseline 1.12.2 definitions apply to 1.12.2 and newer; Baubles and
     * Thaumcraft definitions are scoped to 1.12.2 only.
     */
    private static DefinitionScope scopeFor(CompatMod mod, String commandClass) {
        if ("minecraft".equals(mod.identifier())) {
            return new DefinitionScope(BASELINE_MINECRAFT_VERSION, null);
        }
        return new DefinitionScope(BASELINE_MINECRAFT_VERSION, BASELINE_MINECRAFT_VERSION);
    }

    private static String normalizeVersion(String minecraftVersion) {
        if (minecraftVersion == null || minecraftVersion.trim().isEmpty()) {
            return BASELINE_MINECRAFT_VERSION;
        }
        return minecraftVersion.trim();
    }

    static int compareVersions(String left, String right) {
        String[] leftParts = left.split("\\.");
        String[] rightParts = right.split("\\.");
        int length = Math.max(leftParts.length, rightParts.length);

        for (int i = 0; i < length; i++) {
            String leftPart = i < leftParts.length ? leftParts[i] : "0";
            String rightPart = i < rightParts.length ? rightParts[i] : "0";

            int comparison;
            try {
                comparison = Integer.compare(Integer.parseInt(leftPart), Integer.parseInt(rightPart));
            } catch (NumberFormatException e) {
                comparison = leftPart.compareTo(rightPart);
            }
            if (comparison != 0) return comparison;
        }
        return 0;
    }

    public String getMinecraftVersion() {
        return this.minecraftVersion;
    }

    @SuppressWarnings("unchecked")
    public <S> LiteralCommandNode<S> getCompatCommand(String commandLiteral) {
        if (commandLiteral == null || commandLiteral.isEmpty()) return null;
        return (LiteralCommandNode<S>) this.commandsByLiteral.get(commandLiteral.toLowerCase(Locale.ROOT));
    }

    @SuppressWarnings("unchecked")
    public <S> LiteralCommandNode<S> getCompatCommandForClass(String className) {
        if (className == null || className.isEmpty()) return null;
        return (LiteralCommandNode<S>) this.commandsByClass.get(className);
    }

    public boolean hasCompatForClass(String className) {
        return className != null && this.commandsByClass.containsKey(className);
    }

    public Set<String> getCommandNames() {
        return Collections.unmodifiableSet(new TreeSet<>(this.commandNames));
    }

    private static final class DefinitionScope {
        private final String minVersion;
        private final String maxVersion;

        private DefinitionScope(String minVersion, String maxVersion) {
            this.minVersion = minVersion;
            this.maxVersion = maxVersion;
        }

        private boolean includes(String version) {
            if (minVersion != null && compareVersions(version, minVersion) < 0) return false;
            return maxVersion == null || compareVersions(version, maxVersion) <= 0;
        }
    }
}
