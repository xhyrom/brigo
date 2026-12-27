package dev.xhyrom.brigo.relay;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;
import dev.xhyrom.brigo.util.SuggestionProviders;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Versioned codec for the client command tree payload sent over the
 * {@link PayloadChannel#COMMANDS} channel.
 *
 * <p>Payload layout: a 4-byte big-endian magic {@link #MAGIC} ({@code BRGO}),
 * a 1-byte protocol version ({@link #PROTOCOL_VERSION}), then the command tree
 * itself: node entry count, one entry per node (flags, child ids, optional
 * redirect id, node data) and finally the root node id. Nodes are enumerated
 * breadth-first starting at the root, so child/redirect ids may reference
 * entries written later; the decoder resolves them regardless of order.
 *
 * <p>Payloads without the header (for example from older Brigo releases),
 * with an unsupported version, or with malformed bodies are rejected with
 * {@link ProtocolException} so callers can fall back to local handling.
 */
public final class CommandTreeCodec {
    /**
     * Magic prefix of every command tree payload, the ASCII string {@code BRGO}.
     */
    public static final int MAGIC = 0x4252474F;
    /**
     * Current wire protocol version written into the payload header.
     */
    public static final int PROTOCOL_VERSION = 1;

    private static final int HEADER_BYTES = 5;
    private static final int MAX_STRING_LENGTH = 32767;

    private static final byte NODE_TYPE_ROOT = 0;
    private static final byte NODE_TYPE_LITERAL = 1;
    private static final byte NODE_TYPE_ARGUMENT = 2;

    private static final byte FLAG_HAS_REDIRECT = 8;
    private static final byte FLAG_HAS_COMMAND = 4;
    private static final byte FLAG_HAS_SUGGESTIONS = 16;

    private CommandTreeCodec() {
    }

    /**
     * Encodes the given client command tree, including the versioned header.
     */
    public static byte[] encode(RootCommandNode<ISuggestionProvider> root) {
        Objects.requireNonNull(root, "root");

        Map<CommandNode<ISuggestionProvider>, Integer> ids = new LinkedHashMap<>();
        Deque<CommandNode<ISuggestionProvider>> queue = new ArrayDeque<>();
        queue.add(root);

        CommandNode<ISuggestionProvider> current;
        while ((current = queue.poll()) != null) {
            if (ids.containsKey(current)) continue;
            ids.put(current, ids.size());
            queue.addAll(current.getChildren());

            if (current.getRedirect() != null) {
                queue.add(current.getRedirect());
            }
        }

        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeInt(MAGIC);
        buffer.writeByte(PROTOCOL_VERSION);
        buffer.writeVarInt(ids.size());

        for (CommandNode<ISuggestionProvider> node : ids.keySet()) {
            writeNode(buffer, node, ids);
        }

        buffer.writeVarInt(ids.get(root));
        return buffer.toByteArray();
    }

    /**
     * Decodes a versioned command tree payload.
     *
     * @throws ProtocolException when the header is missing/unsupported or the
     *         body is malformed; the caller should fall back to local handling
     */
    public static RootCommandNode<ISuggestionProvider> decode(byte[] bytes) throws ProtocolException {
        if (bytes == null || bytes.length == 0) {
            throw new ProtocolException("Missing command tree payload");
        }
        if (bytes.length < HEADER_BYTES) {
            throw new ProtocolException("Command tree payload is missing its header");
        }

        BinaryBuffer buffer = new BinaryBuffer(bytes);
        int magic = buffer.readInt();
        if (magic != MAGIC) {
            throw new ProtocolException(String.format("Bad command tree payload magic: 0x%08X", magic));
        }

        int version = buffer.readUnsignedByte();
        if (version != PROTOCOL_VERSION) {
            throw new ProtocolException("Unsupported command tree protocol version: " + version);
        }

        try {
            return readTree(buffer);
        } catch (IllegalArgumentException e) {
            throw new ProtocolException("Malformed command tree payload: " + e.getMessage(), e);
        }
    }

    private static RootCommandNode<ISuggestionProvider> readTree(BinaryBuffer buffer) throws ProtocolException {
        int entryCount = buffer.readVarInt();
        if (entryCount < 0 || entryCount > buffer.readableBytes()) {
            throw new ProtocolException("Invalid command tree entry count: " + entryCount);
        }

        List<Entry> entries = new ArrayList<>(entryCount);
        for (int i = 0; i < entryCount; i++) {
            entries.add(readEntry(buffer));
        }

        int rootIndex = buffer.readVarInt();
        if (rootIndex < 0 || rootIndex >= entries.size()) {
            throw new ProtocolException("Invalid command tree root index: " + rootIndex);
        }

        resolveEntries(entries);

        CommandNode<ISuggestionProvider> rootNode = entries.get(rootIndex).node;
        if (!(rootNode instanceof RootCommandNode)) {
            throw new ProtocolException("Command tree root index does not point at a root node");
        }
        return (RootCommandNode<ISuggestionProvider>) rootNode;
    }

    private static void writeNode(BinaryBuffer buffer,
                                  CommandNode<ISuggestionProvider> node,
                                  Map<CommandNode<ISuggestionProvider>, Integer> ids) {
        byte flags = nodeFlags(node);

        buffer.writeByte(flags);
        buffer.writeVarInt(node.getChildren().size());
        for (CommandNode<ISuggestionProvider> child : node.getChildren()) {
            buffer.writeVarInt(ids.get(child));
        }

        if ((flags & FLAG_HAS_REDIRECT) != 0) {
            buffer.writeVarInt(ids.get(node.getRedirect()));
        }

        writeNodeData(buffer, node, flags);
    }

    private static byte nodeFlags(CommandNode<ISuggestionProvider> node) {
        byte flags = nodeType(node);

        if (node.getRedirect() != null) flags |= FLAG_HAS_REDIRECT;
        if (node.getCommand() != null) flags |= FLAG_HAS_COMMAND;
        if (node instanceof ArgumentCommandNode
                && ((ArgumentCommandNode<ISuggestionProvider, ?>) node).getCustomSuggestions() != null) {
            flags |= FLAG_HAS_SUGGESTIONS;
        }

        return flags;
    }

    private static byte nodeType(CommandNode<ISuggestionProvider> node) {
        if (node instanceof RootCommandNode) return NODE_TYPE_ROOT;
        if (node instanceof LiteralCommandNode) return NODE_TYPE_LITERAL;
        if (node instanceof ArgumentCommandNode) return NODE_TYPE_ARGUMENT;
        throw new IllegalArgumentException("Unknown node type: " + node.getClass().getName());
    }

    private static void writeNodeData(BinaryBuffer buffer, CommandNode<ISuggestionProvider> node, byte flags) {
        if (node instanceof ArgumentCommandNode) {
            ArgumentCommandNode<ISuggestionProvider, ?> argument =
                    (ArgumentCommandNode<ISuggestionProvider, ?>) node;

            buffer.writeString(argument.getName());
            ArgumentTypes.serialize(buffer, argument.getType());

            if ((flags & FLAG_HAS_SUGGESTIONS) != 0) {
                buffer.writeString(SuggestionProviders.getId(argument.getCustomSuggestions()));
            }
        } else if (node instanceof LiteralCommandNode) {
            buffer.writeString(((LiteralCommandNode<ISuggestionProvider>) node).getLiteral());
        }
    }

    private static Entry readEntry(BinaryBuffer buffer) throws ProtocolException {
        byte flags = (byte) buffer.readByte();
        int[] childIndices = buffer.readVarIntArray();
        int redirectIndex = (flags & FLAG_HAS_REDIRECT) != 0 ? buffer.readVarInt() : -1;
        ArgumentBuilder<ISuggestionProvider, ?> builder = createBuilder(buffer, flags);

        return new Entry(flags, childIndices, redirectIndex, builder);
    }

    private static ArgumentBuilder<ISuggestionProvider, ?> createBuilder(BinaryBuffer buffer, byte flags)
            throws ProtocolException {
        int nodeType = flags & 3;

        switch (nodeType) {
            case NODE_TYPE_ROOT:
                return null;
            case NODE_TYPE_LITERAL:
                return LiteralArgumentBuilder.literal(buffer.readString(MAX_STRING_LENGTH));
            case NODE_TYPE_ARGUMENT:
                return createArgumentBuilder(buffer, flags);
            default:
                throw new ProtocolException("Unknown command node type: " + nodeType);
        }
    }

    private static RequiredArgumentBuilder<ISuggestionProvider, ?> createArgumentBuilder(BinaryBuffer buffer, byte flags)
            throws ProtocolException {
        String name = buffer.readString(MAX_STRING_LENGTH);
        ArgumentType<?> argumentType = ArgumentTypes.deserialize(buffer);
        String suggestionsId = (flags & FLAG_HAS_SUGGESTIONS) != 0
                ? buffer.readString(MAX_STRING_LENGTH)
                : null;

        boolean unknownType = argumentType == null;
        if (unknownType) {
            // Unknown server argument types stay usable as a greedy argument
            // instead of dropping the branch and leaving the buffer out of sync.
            argumentType = StringArgumentType.greedyString();
        }

        RequiredArgumentBuilder<ISuggestionProvider, ?> builder =
                RequiredArgumentBuilder.argument(name, argumentType);

        if (suggestionsId != null) {
            builder.suggests(SuggestionProviders.get(suggestionsId));
        } else if (unknownType) {
            builder.suggests(SuggestionProviders.ASK_SERVER);
        }

        return builder;
    }

    private static void resolveEntries(List<Entry> entries) throws ProtocolException {
        List<Entry> unresolved = new ArrayList<>(entries);

        while (!unresolved.isEmpty()) {
            boolean progress = false;
            Iterator<Entry> iterator = unresolved.iterator();

            while (iterator.hasNext()) {
                Entry entry = iterator.next();
                if (entry.tryBuild(entries)) {
                    iterator.remove();
                    progress = true;
                }
            }

            if (!progress) {
                throw new ProtocolException("Impossible command tree: unresolvable node references");
            }
        }
    }

    private static final class Entry {
        private final byte flags;
        private final int[] childIndices;
        private final int redirectIndex;
        private final ArgumentBuilder<ISuggestionProvider, ?> builder;
        private CommandNode<ISuggestionProvider> node;

        private Entry(byte flags, int[] childIndices, int redirectIndex,
                      ArgumentBuilder<ISuggestionProvider, ?> builder) {
            this.flags = flags;
            this.childIndices = childIndices;
            this.redirectIndex = redirectIndex;
            this.builder = builder;
        }

        private boolean tryBuild(List<Entry> allEntries) throws ProtocolException {
            if (this.node != null) return true;

            if (this.redirectIndex >= allEntries.size()) {
                throw new ProtocolException("Invalid redirect index: " + this.redirectIndex);
            }
            if (this.redirectIndex >= 0 && allEntries.get(this.redirectIndex).node == null) return false;

            for (int childIndex : this.childIndices) {
                if (childIndex < 0 || childIndex >= allEntries.size()) {
                    throw new ProtocolException("Invalid child index: " + childIndex);
                }
                if (allEntries.get(childIndex).node == null) return false;
            }

            if (this.redirectIndex >= 0 && this.builder != null) {
                this.builder.redirect(allEntries.get(this.redirectIndex).node);
            }

            if (this.builder == null) {
                this.node = new RootCommandNode<>();
            } else {
                if ((this.flags & FLAG_HAS_COMMAND) != 0) {
                    this.builder.executes(context -> 0);
                }
                this.node = this.builder.build();
            }

            for (int childIndex : this.childIndices) {
                CommandNode<ISuggestionProvider> childNode = allEntries.get(childIndex).node;
                if (!(childNode instanceof RootCommandNode)) {
                    this.node.addChild(childNode);
                }
            }

            return true;
        }
    }
}
