package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class StagedMixinRegistrationsTest {
    @Test void stagingGuardDiscardsDirectRegistrationAndRoutesReflectiveCalls() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "example/Registration", null, "java/lang/Object", null);
        var method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "queue",
                "(Ljava/lang/reflect/Method;)V", null, null);
        method.visitCode();
        method.visitLdcInsn("example.json");
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "org/spongepowered/asm/mixin/Mixins", "addConfiguration", "(Ljava/lang/String;)V", false);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/reflect/Method", "invoke", "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;", false);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(3, 1);
        method.visitEnd();
        writer.visitEnd();
        var node = new org.objectweb.asm.tree.ClassNode();
        new org.objectweb.asm.ClassReader(LegacyCoreModTransformers.coremodPassRedirects(writer.toByteArray(), true)).accept(node, 0);
        assertEquals(Opcodes.POP, node.methods.getFirst().instructions.get(1).getOpcode());
        var call = assertInstanceOf(org.objectweb.asm.tree.MethodInsnNode.class, node.methods.getFirst().instructions.get(5));
        assertEquals(Opcodes.INVOKESTATIC, call.getOpcode());
        assertEquals("invokeFilteringMixins", call.name);
    }

    @Test void capturesDirectRegistrationCallsAndRequiresAnActiveScope() throws Exception {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "example/Registration", null, "java/lang/Object", null);
        var method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "queue", "()V", null, null);
        method.visitCode();
        method.visitLdcInsn("example.json");
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "org/spongepowered/asm/mixin/Mixins", "addConfiguration", "(Ljava/lang/String;)V", false);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 0);
        method.visitEnd();
        writer.visitEnd();
        byte[] rewritten = StagedMixinRegistrations.redirect(writer.toByteArray());
        class Loader extends ClassLoader { Class<?> define() { return defineClass("example.Registration", rewritten, 0, rewritten.length); } }
        var queue = new Loader().define().getMethod("queue");
        var requests = new ArrayList<StagedMixinRegistrations.Request>();
        Path owner = Path.of("example.jar");
        StagedMixinRegistrations.begin(owner, requests);
        try { queue.invoke(null); } finally { StagedMixinRegistrations.end(); }
        assertEquals(java.util.List.of(new StagedMixinRegistrations.Request(owner, "example.json")), requests);
        assertInstanceOf(IllegalStateException.class, assertThrows(java.lang.reflect.InvocationTargetException.class, () -> queue.invoke(null)).getCause());
    }
}
