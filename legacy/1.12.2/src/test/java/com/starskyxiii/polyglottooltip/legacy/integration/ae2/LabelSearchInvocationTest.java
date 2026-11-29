package com.starskyxiii.polyglottooltip.legacy.integration.ae2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public class LabelSearchInvocationTest {
    @Test
    public void selectsUserQueriesWithEitherMatcherAndSkipsTheAssemblerFilter() {
        assertTrue(matches(new VarInsnNode(Opcodes.ALOAD, 3), false));
        assertTrue(matches(new VarInsnNode(Opcodes.ALOAD, 1), true));
        assertFalse(matches(new LdcInsnNode("molecular assembler"), false));
    }

    private static boolean matches(AbstractInsnNode query, boolean jeCharacters) {
        InsnList code = new InsnList();
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "appeng/client/me/ClientDCInternalInv",
                "getName", "()Ljava/lang/String;", false));
        code.add(new LabelNode());
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/String",
                "toLowerCase", "()Ljava/lang/String;", false));
        code.add(query);
        code.add(jeCharacters
                ? new MethodInsnNode(Opcodes.INVOKESTATIC, "me/towdium/jecharacters/util/Match", "contains",
                        "(Ljava/lang/String;Ljava/lang/CharSequence;)Z", false)
                : new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/String", "contains",
                        "(Ljava/lang/CharSequence;)Z", false));
        return LabelSearchInvocation.isQueryLabel(code.getFirst());
    }
}
