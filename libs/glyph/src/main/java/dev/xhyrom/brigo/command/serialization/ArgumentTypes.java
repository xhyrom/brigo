package dev.xhyrom.brigo.command.serialization;

import com.mojang.brigadier.arguments.*;
import dev.xhyrom.brigo.command.argument.*;
import dev.xhyrom.brigo.command.serialization.serializers.*;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

import java.util.HashMap;
import java.util.Map;

public class ArgumentTypes {
    private static final Map<Class<?>, Entry<?>> BY_CLASS = new HashMap<>();
    private static final Map<String, Entry<?>> BY_NAME = new HashMap<>();
    private static boolean initialized;

    public static synchronized <T extends ArgumentType<?>> void register(String pName,
                                                                         Class<T> pClazz,
                                                                         ArgumentSerializer<T> pSerializer) {
        if (BY_CLASS.containsKey(pClazz)) {
            throw new IllegalArgumentException("Class " + pClazz.getName() + " already has a serializer!");
        } else if (BY_NAME.containsKey(pName)) {
            throw new IllegalArgumentException("'" + pName + "' is already a registered serializer!");
        } else {
            Entry<T> entry = new Entry<>(pClazz, pSerializer, pName);
            BY_CLASS.put(pClazz, entry);
            BY_NAME.put(pName, entry);
        }
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        register("brigadier:bool", BoolArgumentType.class, new EmptyArgumentSerializer<>(BoolArgumentType::bool));
        register("brigadier:float", FloatArgumentType.class, new FloatArgumentSerializer());
        register("brigadier:double", DoubleArgumentType.class, new DoubleArgumentSerializer());
        register("brigadier:integer", IntegerArgumentType.class, new IntegerArgumentSerializer());
        register("brigadier:long", LongArgumentType.class, new LongArgumentSerializer());
        register("brigadier:string", StringArgumentType.class, new StringArgumentSerializer());

        for (BrigoArgumentTypes.Entry<?> entry : BrigoArgumentTypes.entries()) {
            registerBrigo(entry);
        }
    }

    private static void ensureInitialized() {
        if (!initialized) {
            init();
        }
    }

    private static <T extends ArgumentType<?>> void registerBrigo(BrigoArgumentTypes.Entry<T> entry) {
        register("brigo:" + entry.getName(), entry.getType(), new EmptyArgumentSerializer<>(entry.getFactory()));
    }

    public static synchronized boolean isRegistered(ArgumentType<?> type) {
        ensureInitialized();
        return type != null && BY_CLASS.containsKey(type.getClass());
    }

    public static synchronized String getName(ArgumentType<?> type) {
        ensureInitialized();
        Entry<?> entry = get(type);
        return entry == null ? null : entry.name;
    }

    private static Entry<?> get(String pType) {
        return BY_NAME.get(pType);
    }

    private static Entry<?> get(ArgumentType<?> pType) {
        return pType == null ? null : BY_CLASS.get(pType.getClass());
    }

    @SuppressWarnings("unchecked")
    public static synchronized <T extends ArgumentType<?>> void serialize(BinaryBuffer pBuffer, T pType) {
        ensureInitialized();
        Entry<T> entry = (Entry<T>) get(pType);

        if (entry == null) {
            pBuffer.writeString("");
        } else {
            pBuffer.writeString(entry.name);
            entry.serializer.serializeToNetwork(pType, pBuffer);
        }
    }

    public static synchronized ArgumentType<?> deserialize(BinaryBuffer pBuffer) {
        ensureInitialized();
        String name = pBuffer.readString(32767);
        Entry<?> entry = get(name);

        if (entry == null) {
            return null;
        } else {
            return entry.serializer.deserializeFromNetwork(pBuffer);
        }
    }

    static class Entry<T extends ArgumentType<?>> {
        public final Class<T> clazz;
        public final ArgumentSerializer<T> serializer;
        public final String name;

        Entry(Class<T> pClazz, ArgumentSerializer<T> pSerializer, String pName) {
            this.clazz = pClazz;
            this.serializer = pSerializer;
            this.name = pName;
        }
    }
}
