package dev.xhyrom.brigo.core;

import cpw.mods.fml.relauncher.IClassTransformer;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.ClassVisitor;
import org.spongepowered.asm.lib.ClassWriter;
import org.spongepowered.asm.lib.MethodVisitor;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.commons.ClassRemapper;
import org.spongepowered.asm.lib.commons.Remapper;

/**
 * Redirects FML 1.5.2's old ASM 4 mod-discovery classes to Mixin's shaded
 * ASM 5 so Java 8 mod classes can be scanned by Forge's metadata parser.
 */
@SuppressWarnings("unused")
public class FMLTransformer implements IClassTransformer {
    public static final String OLD = "org/objectweb/asm/";
    public static final String NEW = "org/spongepowered/asm/lib/";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (name == null || bytes == null) {
            return bytes;
        }
        if (name.equals("cpw.mods.fml.common.ModContainerFactory")
                || name.equals("cpw.mods.fml.common.IASMHook")
                || name.startsWith("cpw.mods.fml.common.discovery.asm")
                || name.startsWith("cpw.mods.fml.common.asm")
                || name.startsWith("net.minecraftforge.transformers")) {
            ClassReader reader = new ClassReader(bytes);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            ClassVisitor visitor = new ClassRemapper(new FMLVisitor(writer), new FMLASMRemapper());
            reader.accept(visitor, 0);
            return writer.toByteArray();
        }
        return bytes;
    }

    public static class FMLVisitor extends ClassVisitor {
        public FMLVisitor(ClassVisitor cv) {
            super(Opcodes.ASM5, cv);
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            return new FMLMethodVisitor(super.visitMethod(access, name, desc, signature, exceptions));
        }
    }

    public static class FMLMethodVisitor extends MethodVisitor {
        public FMLMethodVisitor(MethodVisitor mv) {
            super(327680, mv);
        }

        @Override
        public void visitLdcInsn(Object cst) {
            if (cst instanceof Integer && ((Integer) cst) == 262144) {
                super.visitLdcInsn(327680);
                return;
            }
            super.visitLdcInsn(cst);
        }
    }

    public static class FMLASMRemapper extends Remapper {
        @Override
        public String map(String name) {
            if (name.equals("org/objectweb/asm/commons/RemappingClassAdapter")) {
                return "org/spongepowered/asm/lib/commons/ClassRemapper";
            }
            if (name.startsWith(OLD)) {
                return NEW + name.substring(OLD.length());
            }
            return name;
        }
    }
}
