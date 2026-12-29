package dev.xhyrom.brigo.version.v1_6_4;

import com.mojang.brigadier.tree.RootCommandNode;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.lattice.ClientBackend;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.relay.CommandTreeCodec;
import dev.xhyrom.brigo.relay.PayloadChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.NetClientHandler;
import net.minecraft.network.packet.Packet203AutoComplete;
import net.minecraft.network.packet.Packet250CustomPayload;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

/**
 * Minecraft 1.6.4 client-side {@link ClientBackend}: sends tab-complete
 * requests over the connection and delegates game-data lookups to
 * {@link SuggestionDataProviderImpl}.
 */
public final class ClientBridge implements ClientBackend {
    private final NetClientHandler connection;
    private final SuggestionDataProviderImpl dataProvider;

    public ClientBridge(NetClientHandler connection, Minecraft mc) {
        this.connection = connection;
        this.dataProvider = new SuggestionDataProviderImpl(connection, mc);
    }

    @Override
    public void sendTabCompleteRequest(String command) {
        if (this.connection == null) {
            // Throwing lets the runtime's queue drain the request and complete
            // it empty instead of leaving a dangling FIFO entry.
            throw new IllegalStateException("Cannot send tab completion without a connection");
        }

        // 1.6.4 uses Packet203AutoComplete in both directions and only
        // carries the command string.
        this.connection.addToSendQueue(new Packet203AutoComplete(command == null ? "" : command));
    }

    @Override
    public void sendForcedSuggestions() {
        // Legacy 1.6.4 obtains the server command list through a bare "/"
        // tab-complete request; its response registers the local fallback tree.
        sendTabCompleteRequest("/");
    }

    @Override
    public Collection<String> getExternalCommandNames() {
        Platform platform = BrigoClient.platform();
        return platform == null ? Collections.emptyList() : platform.clientCommandNames(this.connection);
    }

    @Override
    public CompletableFuture<Suggestions> getExternalCommandSuggestions(String command) {
        Platform platform = BrigoClient.platform();
        return platform == null ? null : platform.clientCommandSuggestions(this.connection, command);
    }

    @Override
    public Collection<String> getPlayerNames() {
        return this.dataProvider.getPlayerNames();
    }

    @Override
    public Collection<String> getScoreboardObjectives() {
        return this.dataProvider.getScoreboardObjectives();
    }

    @Override
    public Collection<String> getScoreboardTeams() {
        return this.dataProvider.getScoreboardTeams();
    }

    @Override
    public Collection<String> getRecipes() {
        return this.dataProvider.getRecipes();
    }

    @Override
    public Collection<String> getAdvancements() {
        return this.dataProvider.getAdvancements();
    }

    @Override
    public Collection<String> getCommandNames() {
        return this.dataProvider.getCommandNames();
    }

    @Override
    public Collection<String> getGameRules() {
        return this.dataProvider.getGameRules();
    }

    @Override
    public Collection<String> getRegistryValues(RegistryKind kind) {
        return this.dataProvider.getRegistryValues(kind);
    }

    @Override
    public Collection<String> getScoreboardDisplaySlots() {
        return this.dataProvider.getScoreboardDisplaySlots();
    }

    @Override
    public Collection<String> getScoreCriteria() {
        return this.dataProvider.getScoreCriteria();
    }

    @Override
    public Collection<String> getStatTypes() {
        return this.dataProvider.getStatTypes();
    }

    @Override
    public Collection<String> getSoundCategories() {
        return this.dataProvider.getSoundCategories();
    }

    @Override
    public Collection<String> getTeamOptionValues(String option) {
        return this.dataProvider.getTeamOptionValues(option);
    }

    @Override
    public Collection<String> getEntitySelectorOptions() {
        return this.dataProvider.getEntitySelectorOptions();
    }

    @Override
    public Collection<String> getEntitySelectorShorthands() {
        return this.dataProvider.getEntitySelectorShorthands();
    }

    @Override
    public Collection<String> getEntitySelectorGameModes() {
        return this.dataProvider.getEntitySelectorGameModes();
    }

    @Override
    public Collection<String> getTeamOptions() {
        return this.dataProvider.getTeamOptions();
    }

    @Override
    public Collection<String> getItemSlots(boolean block) {
        return this.dataProvider.getItemSlots(block);
    }

    @Override
    public boolean isBooleanGameRule(String rule) {
        return this.dataProvider.isBooleanGameRule(rule);
    }

    @Override
    public BlockCoordinates getTargetedBlock() {
        return this.dataProvider.getTargetedBlock();
    }

    /**
     * Encodes a server-built client command tree with the versioned relay
     * payload format and wraps it in a {@code brigo:commands} custom payload
     * packet. Used by {@link ServerBridge} to sync the tree to players.
     */
    public static Packet250CustomPayload encodeCommandsPayload(RootCommandNode<ISuggestionProvider> root) {
        byte[] payload = CommandTreeCodec.encode(root);
        return new Packet250CustomPayload(PayloadChannel.COMMANDS, payload);
    }
}
