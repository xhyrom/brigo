package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import java.util.Arrays;
import java.util.Collection;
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
    public Collection<String> getExamples() {
        return Arrays.asList("1", "~", "~-0.5");
    }
}
