package com.starskyxiii.polyglottooltip.legacy.integration.ae2;

import java.util.Collection;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.injection.points.BeforeInvoke;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;

/** Selects getName().toLowerCase() followed by a contains check against a query local. */
public final class LabelSearchInvocation extends BeforeInvoke {
    public static final String ID = "com.starskyxiii.polyglottooltip.legacy.integration.ae2.LabelSearchInvocation";

    public LabelSearchInvocation(InjectionPointData data) {
        super(data);
    }

    @Override
    protected boolean addInsn(InsnList insns, Collection<AbstractInsnNode> nodes, AbstractInsnNode name) {
        return isQueryLabel(name) && super.addInsn(insns, nodes, name);
    }

    static boolean isQueryLabel(AbstractInsnNode name) {
        AbstractInsnNode lower = nextInstruction(name);
        if (!isCall(lower, "java/lang/String", "toLowerCase", "()Ljava/lang/String;")) {
            return false;
        }
        // UEL's assembler-only filter loads a constant here instead of the user's query.
        AbstractInsnNode query = nextInstruction(lower);
        if (query == null || query.getOpcode() != Opcodes.ALOAD) {
            return false;
        }
        AbstractInsnNode match = nextInstruction(query);
        return isCall(match, "java/lang/String", "contains", "(Ljava/lang/CharSequence;)Z")
                || isCall(match, "me/towdium/jecharacters/util/Match", "contains", "(Ljava/lang/String;Ljava/lang/CharSequence;)Z");
    }

    private static AbstractInsnNode nextInstruction(AbstractInsnNode node) {
        do {
            node = node.getNext();
        } while (node != null && node.getOpcode() < 0);
        return node;
    }

    private static boolean isCall(AbstractInsnNode node, String owner, String name, String desc) {
        if (!(node instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode call = (MethodInsnNode) node;
        return owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc);
    }
}
