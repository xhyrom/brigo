package dev.xhyrom.brigo.command.serialization;

import com.mojang.brigadier.arguments.ArgumentType;
import dev.xhyrom.brigo.command.argument.BrigoArgumentTypes;
import me.lucko.commodore.file.ArgumentTypeParser;
import me.lucko.commodore.file.ParseException;
import me.lucko.commodore.file.TokenStream;

public class BrigoArgumentTypeParser implements ArgumentTypeParser {
    public static final BrigoArgumentTypeParser INSTANCE = new BrigoArgumentTypeParser();

    private BrigoArgumentTypeParser() {
    }

    @Override
    public boolean canParse(String namespace, String name) {
        return "brigo".equals(namespace) && BrigoArgumentTypes.get(name) != null;
    }

    @Override
    public ArgumentType<?> parse(String namespace, String name, TokenStream tokens) throws ParseException {
        ArgumentType<?> type = BrigoArgumentTypes.get(name);
        if (type == null) {
            throw tokens.createException("Unknown argument type: " + namespace + ":" + name);
        }
        return type;
    }
}
