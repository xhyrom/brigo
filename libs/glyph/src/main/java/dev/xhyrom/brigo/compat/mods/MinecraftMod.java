package dev.xhyrom.brigo.compat.mods;

import dev.xhyrom.brigo.compat.CompatMod;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MinecraftMod implements CompatMod {
    @Override
    public String identifier() {
        return "minecraft";
    }

    @Override
    public Collection<String> commands() {
        return Arrays.asList(
                // Server commands
                "net.minecraft.command.server.CommandAchievement",
                "net.minecraft.command.server.CommandBanIp",
                "net.minecraft.command.server.CommandBanPlayer",
                "net.minecraft.command.server.CommandBroadcast",
                "net.minecraft.command.server.CommandDeOp",
                "net.minecraft.command.server.CommandEmote",
                "net.minecraft.command.server.CommandListBans",
                "net.minecraft.command.server.CommandListPlayers",
                "net.minecraft.command.server.CommandMessage",
                "net.minecraft.command.server.CommandNetstat",
                "net.minecraft.command.server.CommandMessageRaw",
                "net.minecraft.command.server.CommandOp",
                "net.minecraft.command.server.CommandPardonIp",
                "net.minecraft.command.server.CommandPardonPlayer",
                "net.minecraft.command.server.CommandPublishLocalServer",
                "net.minecraft.command.server.CommandSaveAll",
                "net.minecraft.command.server.CommandSaveOff",
                "net.minecraft.command.server.CommandSaveOn",
                "net.minecraft.command.server.CommandScoreboard",
                "net.minecraft.command.server.CommandSetBlock",
                "net.minecraft.command.server.CommandSetDefaultSpawnpoint",
                "net.minecraft.command.server.CommandStop",
                "net.minecraft.command.server.CommandSummon",
                "net.minecraft.command.server.CommandTeleport",
                "net.minecraft.command.server.CommandTestFor",
                "net.minecraft.command.server.CommandTestForBlock",
                "net.minecraft.command.server.CommandWhitelist",

                // Main commands
                "net.minecraft.command.AdvancementCommand",
                "net.minecraft.command.CommandBlockData",
                "net.minecraft.command.CommandClearInventory",
                "net.minecraft.command.CommandClone",
                "net.minecraft.command.CommandCompare",
                "net.minecraft.command.CommandDebug",
                "net.minecraft.command.CommandDefaultGameMode",
                "net.minecraft.command.CommandDifficulty",
                "net.minecraft.command.CommandEffect",
                "net.minecraft.command.CommandEnchant",
                "net.minecraft.command.CommandEntityData",
                "net.minecraft.command.CommandExecuteAt",
                "net.minecraft.command.CommandFill",
                "net.minecraft.command.CommandFunction",
                "net.minecraft.command.CommandGameMode",
                "net.minecraft.command.CommandGameRule",
                "net.minecraft.command.CommandGive",
                "net.minecraft.command.CommandHelp",
                "net.minecraft.command.CommandKill",
                "net.minecraft.command.CommandLocate",
                "net.minecraft.command.CommandParticle",
                "net.minecraft.command.CommandPlaySound",
                "net.minecraft.command.CommandReload",
                "net.minecraft.command.CommandReplaceItem",
                "net.minecraft.command.CommandServerKick",
                "net.minecraft.command.CommandSetPlayerTimeout",
                "net.minecraft.command.CommandSetSpawnpoint",
                "net.minecraft.command.CommandShowSeed",
                "net.minecraft.command.CommandSpreadPlayers",
                "net.minecraft.command.CommandStats",
                "net.minecraft.command.CommandStopSound",
                "net.minecraft.command.CommandTime",
                "net.minecraft.command.CommandTitle",
                "net.minecraft.command.CommandToggleDownfall",
                "net.minecraft.command.CommandTP",
                "net.minecraft.command.CommandTrigger",
                "net.minecraft.command.CommandWeather",
                "net.minecraft.command.CommandWorldBorder",
                "net.minecraft.command.CommandXP",
                "net.minecraft.command.RecipeCommand",

                // Minecraft 1.4.7 / 1.5.2 / 1.6.4 legacy class names, scoped per
                // version in scopes.properties (renamed in 1.7.10).
                "net.minecraft.command.CommandServerBan",
                "net.minecraft.command.CommandServerBanIp",
                "net.minecraft.command.CommandServerBanlist",
                "net.minecraft.command.CommandServerDeop",
                "net.minecraft.command.CommandServerEmote",
                "net.minecraft.command.CommandServerList",
                "net.minecraft.command.CommandServerMessage",
                "net.minecraft.command.CommandServerOp",
                "net.minecraft.command.CommandServerPardon",
                "net.minecraft.command.CommandServerPardonIp",
                "net.minecraft.command.CommandServerPublishLocal",
                "net.minecraft.command.CommandServerSaveAll",
                "net.minecraft.command.CommandServerSaveOff",
                "net.minecraft.command.CommandServerSaveOn",
                "net.minecraft.command.CommandServerSay",
                "net.minecraft.command.CommandServerStop",
                "net.minecraft.command.CommandServerTp",
                "net.minecraft.command.CommandServerWhitelist",
                "net.minecraft.scoreboard.ServerCommandScoreboard",
                "net.minecraft.scoreboard.ServerCommandTestFor"
        );
    }

    @Override
    public Map<String, Collection<String>> aliases() {
        Map<String, Collection<String>> aliases = new HashMap<>();
        aliases.put("net.minecraft.command.CommandServerMessage", Arrays.asList("msg", "w"));
        aliases.put("net.minecraft.command.server.CommandMessage", Arrays.asList("msg", "w"));
        aliases.put("net.minecraft.command.CommandHelp", Collections.singletonList("?"));
        return aliases;
    }
}
