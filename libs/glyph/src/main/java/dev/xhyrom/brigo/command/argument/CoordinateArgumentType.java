package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

public final class CoordinateArgumentType extends BrigoArgumentType {
    private static final CoordinateArgumentType INSTANCE = new CoordinateArgumentType();
    private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)");
    private static final SimpleCommandExceptionType INVALID_COORDINATE =
            new SimpleCommandExceptionType(new LiteralMessage("Expected a coordinate"));

    private CoordinateArgumentType() {
    }

    public static CoordinateArgumentType coordinate() {
        return INSTANCE;
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        String value = super.parse(reader);
        if (value.isEmpty()) return value;

        String number = value;
        if (value.charAt(0) == '~') {
            number = value.substring(1);
        }

        if (!number.isEmpty() && !NUMBER.matcher(number).matches()) {
            throw INVALID_COORDINATE.createWithContext(reader);
        }

        return value;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Object source = context.getSource();
        if (!(source instanceof SuggestionDataProvider)) {
            return builder.buildFuture();
        }

        String axis = findAxis(context, builder.getStart());
        if (axis == null) {
            return builder.buildFuture();
        }

        BlockCoordinates target = ((SuggestionDataProvider) source).getTargetedBlock();
        String value;
        if (target == null) {
            value = "~";
        } else if ("x".equals(axis)) {
            value = Integer.toString(target.x);
        } else if ("y".equals(axis)) {
            value = Integer.toString(target.y);
        } else {
            value = Integer.toString(target.z);
        }

        suggest(builder, Collections.singletonList(value));
        return builder.buildFuture();
    }

    private static String findAxis(CommandContext<?> context, int suggestionStart) {
        List<? extends ParsedCommandNode<?>> nodes = context.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            return null;
        }

        ParsedCommandNode<?> last = nodes.get(nodes.size() - 1);
        CommandNode<?> lastNode = last.getNode();

        if (last.getRange().getStart() == suggestionStart &&
                lastNode instanceof ArgumentCommandNode &&
                ((ArgumentCommandNode<?, ?>) lastNode).getType() instanceof CoordinateArgumentType) {
            return axisForNode(lastNode.getName());
        }

        for (CommandNode<?> child : lastNode.getChildren()) {
            if (child instanceof ArgumentCommandNode &&
                    ((ArgumentCommandNode<?, ?>) child).getType() instanceof CoordinateArgumentType) {
                String axis = axisForNode(child.getName());
                if (axis != null) {
                    return axis;
                }
            }
        }

        return null;
    }

    private static String axisForNode(String name) {
        if (name == null || name.isEmpty() || "xRot".equals(name) || "yRot".equals(name)) {
            return null;
        }

        switch (name.charAt(0)) {
            case 'x':
                return "x";
            case 'y':
                return "y";
            case 'z':
                return "z";
            default:
                return null;
        }
    }

    @Override
    public Collection<String> getExamples() {
        return Arrays.asList("1", "~", "~-0.5");
    }
}
