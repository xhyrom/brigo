package dev.xhyrom.brigo.client;

import com.google.common.collect.Lists;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.accessor.NetHandlerPlayClientExtras;
import dev.xhyrom.brigo.config.BrigoConfig;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancementManager;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.network.play.client.CPacketTabComplete;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class ClientSuggestionProvider implements ISuggestionProvider {
    private final NetHandlerPlayClient connection;
    private final Minecraft mc;
    private final Deque<PendingRequest> pendingRequests = new ArrayDeque<>();

    public ClientSuggestionProvider(NetHandlerPlayClient connection, Minecraft mc) {
        this.connection = connection;
        this.mc = mc;
    }

    public Collection<String> getPlayerNames() {
        List<String> list = Lists.newArrayList();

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
            List<String> names = Lists.newArrayList();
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

            List<String> names = Lists.newArrayList();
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
            if (this.connection instanceof NetHandlerPlayClientExtras) {
                CommandDispatcher<ISuggestionProvider> dispatcher =
                        ((NetHandlerPlayClientExtras) this.connection).brigo$commands();
                if (dispatcher != null) {
                    RootCommandNode<ISuggestionProvider> root = dispatcher.getRoot();
                    List<String> names = Lists.newArrayList();
                    for (CommandNode<ISuggestionProvider> child : root.getChildren()) {
                        String name = child.getName();
                        if (name != null && !name.isEmpty()) names.add(name);
                    }
                    return names;
                }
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
    public boolean isBooleanGameRule(String rule) {
        try {
            return this.mc != null
                    && this.mc.world != null
                    && rule != null
                    && this.mc.world.getGameRules().areSameType(rule, net.minecraft.world.GameRules.ValueType.BOOLEAN_VALUE);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public BlockPos getTargetedBlockPos() {
        try {
            if (this.mc != null && this.mc.objectMouseOver != null &&
                    this.mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) {
                return this.mc.objectMouseOver.getBlockPos();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public CompletableFuture<Suggestions> getSuggestionsFromServer(CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
        if (!BrigoConfig.isAskServer()) {
            return suggestionsBuilder.buildFuture();
        }
        return requestSuggestions(context.getInput());
    }

    public CompletableFuture<Suggestions> getSuggestionsFromServer() {
        return requestSuggestions("/");
    }

    private CompletableFuture<Suggestions> requestSuggestions(String command) {
        if (this.connection == null) {
            return Suggestions.empty();
        }

        PendingRequest request = new PendingRequest(command);
        synchronized (this.pendingRequests) {
            this.pendingRequests.addLast(request);
        }
        this.connection.sendPacket(new CPacketTabComplete(command, null, false));
        return request.future;
    }

    public void handleTabComplete(String[] matches) {
        PendingRequest request;
        synchronized (this.pendingRequests) {
            request = this.pendingRequests.pollFirst();
        }

        if (request == null) return;

        request.complete(matches);
    }

    private static class PendingRequest {
        private final String command;
        private final CompletableFuture<Suggestions> future = new CompletableFuture<>();

        private PendingRequest(String command) {
            this.command = command == null ? "" : command;
        }

        private void complete(String[] matches) {
            if (this.future.isDone()) return;

            int lastWordStart = this.command.lastIndexOf(' ') + 1;
            StringRange range = StringRange.between(lastWordStart, this.command.length());
            List<Suggestion> suggestions = Lists.newArrayList();

            if (matches != null) {
                for (String match : matches) {
                    if (match == null || match.isEmpty()) continue;
                    suggestions.add(new Suggestion(range, match));
                }
            }

            this.future.complete(new Suggestions(range, suggestions));
        }
    }
}
