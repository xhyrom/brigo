package dev.xhyrom.brigo;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.CommandTreeConverter;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.util.SuggestionProviders;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandTreeConverterTest {
    @BeforeAll
    static void initTypes() {
        ArgumentTypes.init();
    }

    private static final class Source {
        private final Set<String> allowed;

        private Source(String... allowed) {
            this.allowed = new HashSet<>(Arrays.asList(allowed));
        }

        boolean canUse(String name) {
            return allowed.contains(name);
        }
    }

    private static final class NoopProvider implements ISuggestionProvider {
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

    @Test
    void convertsRedirectsAliasesAndFiltersPermissions() {
        Source source = new Source("tell", "msg", "w");
        RootCommandNode<Source> serverRoot = new RootCommandNode<>();

        LiteralCommandNode<Source> tell = LiteralArgumentBuilder.<Source>literal("tell")
                .requires(s -> s.canUse("tell"))
                .then(RequiredArgumentBuilder.<Source, String>argument("message", StringArgumentType.greedyString())
                        .executes(context -> 1))
                .executes(context -> 1)
                .build();
        serverRoot.addChild(tell);
        serverRoot.addChild(LiteralArgumentBuilder.<Source>literal("msg")
                .requires(s -> s.canUse("msg"))
                .redirect(tell)
                .build());
        serverRoot.addChild(LiteralArgumentBuilder.<Source>literal("w")
                .requires(s -> s.canUse("w"))
                .redirect(tell)
                .build());
        serverRoot.addChild(LiteralArgumentBuilder.<Source>literal("secret")
                .requires(s -> s.canUse("secret"))
                .executes(context -> 1)
                .build());

        Map<CommandNode<Source>, CommandNode<ISuggestionProvider>> mapping = new HashMap<>();
        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();
        new CommandTreeConverter<>(mapping, source).convertChildren(serverRoot, clientRoot);

        CommandNode<ISuggestionProvider> convertedTell = clientRoot.getChild("tell");
        assertNotNull(convertedTell);
        assertEquals(1, convertedTell.getChildren().size());
        assertNotNull(convertedTell.getCommand());

        CommandNode<ISuggestionProvider> convertedMsg = clientRoot.getChild("msg");
        CommandNode<ISuggestionProvider> convertedW = clientRoot.getChild("w");
        assertNotNull(convertedMsg);
        assertNotNull(convertedW);
        assertSame(convertedTell, convertedMsg.getRedirect());
        assertSame(convertedTell, convertedW.getRedirect());
        assertNull(clientRoot.getChild("secret"));
        assertSame(clientRoot, mapping.get(serverRoot));
        assertSame(convertedTell, mapping.get(tell));

        Source denied = new Source("tell");
        RootCommandNode<ISuggestionProvider> deniedRoot = new RootCommandNode<>();
        new CommandTreeConverter<>(new HashMap<>(), denied).convertChildren(serverRoot, deniedRoot);
        assertNotNull(deniedRoot.getChild("tell"));
        assertNull(deniedRoot.getChild("msg"));
        assertNull(deniedRoot.getChild("w"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void downgradesUnknownArgumentTypeToGreedyStringWithServerSuggestions() {
        ArgumentType<String> unknownType = new ArgumentType<String>() {
            @Override
            public String parse(StringReader reader) throws CommandSyntaxException {
                return reader.readString();
            }
        };

        RootCommandNode<Source> serverRoot = new RootCommandNode<>();
        serverRoot.addChild(LiteralArgumentBuilder.<Source>literal("mystery")
                .then(RequiredArgumentBuilder.<Source, String>argument("value", unknownType)
                        .executes(context -> 1))
                .build());

        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();
        new CommandTreeConverter<>(new HashMap<>(), new Source("mystery"))
                .convertChildren(serverRoot, clientRoot);

        CommandNode<ISuggestionProvider> literal = clientRoot.getChild("mystery");
        assertNotNull(literal);
        CommandNode<ISuggestionProvider> argument = literal.getChild("value");
        assertNotNull(argument);
        assertTrue(argument instanceof ArgumentCommandNode);

        ArgumentCommandNode<ISuggestionProvider, ?> argumentNode =
                (ArgumentCommandNode<ISuggestionProvider, ?>) argument;
        assertTrue(argumentNode.getType() instanceof StringArgumentType);
        assertEquals(StringArgumentType.StringType.GREEDY_PHRASE,
                ((StringArgumentType) argumentNode.getType()).getType());
        assertSame(SuggestionProviders.ASK_SERVER, argumentNode.getCustomSuggestions());
        assertNotNull(argumentNode.getCommand());
    }

    @Test
    @SuppressWarnings("unchecked")
    void keepsLocalSuggestionsDuringConversion() throws Exception {
        SuggestionProvider<ISuggestionProvider> localProvider = (context, builder) -> {
            builder.suggest("local-choice");
            return builder.buildFuture();
        };
        SuggestionProvider<ISuggestionProvider> wrapped =
                SuggestionProviders.register("test:local", localProvider);

        NoopProvider source = new NoopProvider();
        RootCommandNode<ISuggestionProvider> serverRoot = new RootCommandNode<>();
        serverRoot.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal("local")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument("value", StringArgumentType.word())
                        .suggests(wrapped))
                .build());
        serverRoot.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal("flag")
                .then(RequiredArgumentBuilder.<ISuggestionProvider, Boolean>argument("value", BoolArgumentType.bool()))
                .build());

        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();
        new CommandTreeConverter<ISuggestionProvider>(new HashMap<>(), source)
                .convertChildren(serverRoot, clientRoot);

        ArgumentCommandNode<ISuggestionProvider, ?> localArg =
                (ArgumentCommandNode<ISuggestionProvider, ?>) clientRoot.getChild("local").getChild("value");
        assertNotNull(localArg);
        assertNotNull(localArg.getCustomSuggestions());
        assertEquals("test:local", SuggestionProviders.getId(localArg.getCustomSuggestions()));

        Suggestions localSuggestions = localArg.getCustomSuggestions()
                .getSuggestions(null, new SuggestionsBuilder("local lo", 6))
                .get(2, TimeUnit.SECONDS);
        List<String> texts = localSuggestions.getList().stream()
                .map(s -> s.getText())
                .collect(Collectors.toList());
        assertTrue(texts.contains("local-choice"));

        CommandDispatcher<ISuggestionProvider> dispatcher = new CommandDispatcher<>(clientRoot);
        String input = "flag ";
        Suggestions boolSuggestions = dispatcher
                .getCompletionSuggestions(dispatcher.parse(input, source), input.length())
                .get(2, TimeUnit.SECONDS);
        List<String> boolTexts = boolSuggestions.getList().stream()
                .map(s -> s.getText())
                .collect(Collectors.toList());
        assertTrue(boolTexts.contains("true"));
        assertTrue(boolTexts.contains("false"));
    }
}