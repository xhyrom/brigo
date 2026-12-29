package dev.xhyrom.brigo.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.ClassVisitor;
import org.spongepowered.asm.lib.ClassWriter;
import org.spongepowered.asm.lib.MethodVisitor;
import org.spongepowered.asm.lib.Opcodes;

/**
 * Strips Java 8 MethodParameters attributes before FML 1.6.4's ASM 4.1
 * transformers rewrite the class. ASM 4.1 copies unknown attributes verbatim
 * but rewrites the constant pool, which leaves stale indices in
 * MethodParameters and breaks later ASM 5 readers such as Mixin.
 */
@SuppressWarnings("unused")
public class MethodParametersStripper implements IClassTransformer {
    private static final byte[] MARKER = "MethodParameters".getBytes();

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !contains(bytes, MARKER)) {
            return bytes;
        }
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String methodName, String descriptor,
                                             String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5,
                        super.visitMethod(access, methodName, descriptor, signature, exceptions)) {
                    @Override
                    public void visitParameter(String parameterName, int parameterAccess) {
                        // Drop the MethodParameters attribute entry.
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
