package industries.angelic.mobrewindiceandfire.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.EntityLivingBase;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import com.github.alexthe666.citadel.client.model.AdvancedEntityModel;
import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.basic.BasicModelPart;
import com.google.common.io.ByteStreams;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;

/** Read the pinned models' literal box and joint tables without loading any 1.20 classes. */
class CitadelRig extends AdvancedEntityModel<EntityLivingBase> {

    private final Map<String, AdvancedModelBox> boxes = new LinkedHashMap<>();
    private final List<BasicModelPart> roots = new ArrayList<>();

    CitadelRig(String name, int count) {
        String path = "com/github/alexthe666/iceandfire/client/model/Model" + name + ".class";
        try (InputStream in = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
            if (in == null) throw new IOException("Missing " + path);
            byte[] bytes = ByteStreams.toByteArray(in);
            // The constructors use Java 8 constants, but 1.7.10's ASM 5 rejects a Java 17 class header.
            bytes[7] = Opcodes.V1_8;
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            for (Object raw : node.methods) {
                MethodNode method = (MethodNode) raw;
                String constructor = switch (name) {
                    case "DreadLichSkull", "Ghost", "DreadKnight", "DreadLich", "DreadGhoul" -> "(F)V";
                    case "HydraHead" -> "(I)V";
                    case "DreadThrall" -> "(FZ)V";
                    default -> "()V";
                };
                if ("<init>".equals(method.name) && constructor.equals(method.desc)) read(method);
            }
            for (AdvancedModelBox part : boxes.values()) {
                if (part.getParent() == null) roots.add(part);
            }
            int expectedRoots = name.startsWith("Cockatrice") ? 3 : name.equals("DreadLichSkull") ? 2 : 1;
            if (boxes.size() != count || roots.size() != expectedRoots) throw new IOException(
                "Unexpected " + name + " skeleton with " + boxes.size() + " parts and " + roots.size() + " roots");
            updateDefaultPose();
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Cannot read " + name + " from Ice and Fire 2.1.13 beta 5", ex);
        }
    }

    private void read(MethodNode method) {
        for (AbstractInsnNode op = method.instructions.getFirst(); op != null; op = op.getNext()) {
            // The Thrall constructor has a second set of boxes for its armor layer.
            if (op.getOpcode() == Opcodes.IFEQ && "(FZ)V".equals(method.desc)) {
                op = ((org.objectweb.asm.tree.JumpInsnNode) op).label;
                continue;
            }
            if (op.getOpcode() == Opcodes.PUTFIELD) {
                String field = ((FieldInsnNode) op).name;
                switch (field) {
                    case "texWidth":
                        texWidth = (int) number(op, 1);
                        break;
                    case "texHeight":
                        texHeight = (int) number(op, 1);
                        break;
                    case "mirror":
                        box(op, 2).mirror = number(op, 1) != 0;
                        break;
                    default:
                        String desc = ((FieldInsnNode) op).desc;
                        if (desc.endsWith("/AdvancedModelBox;") || desc.endsWith("/HideableModelRenderer;")) {
                            AdvancedModelBox b = new AdvancedModelBox(this, (int) number(op, 3), (int) number(op, 2));
                            b.boxName = field;
                            boxes.put(field, b);
                        }
                }
            } else if (op.getOpcode() == Opcodes.INVOKEVIRTUAL) {
                switch (((MethodInsnNode) op).name) {
                    case "setPos":
                        box(op, 4).setPos(number(op, 3), number(op, 2), number(op, 1));
                        break;
                    case "addBox":
                        // Ghost's biped constructor uses three dilation arguments. We load the zero-scale model.
                        if (((MethodInsnNode) op).desc.startsWith("(FFFFFFFFF)")) {
                            box(op, 10).addBox(
                                number(op, 9),
                                number(op, 8),
                                number(op, 7),
                                number(op, 6),
                                number(op, 5),
                                number(op, 4),
                                number(op, 3),
                                number(op, 2),
                                0);
                            break;
                        }
                        if (op.getPrevious()
                            .getOpcode() == Opcodes.FSUB) {
                            // Skull expansion is modelScale - 0.5.
                            box(op, 10).addBox(
                                number(op, 9),
                                number(op, 8),
                                number(op, 7),
                                number(op, 6),
                                number(op, 5),
                                number(op, 4),
                                number(op, 3) - number(op, 2));
                            break;
                        }
                        box(op, 8).addBox(
                            number(op, 7),
                            number(op, 6),
                            number(op, 5),
                            number(op, 4),
                            number(op, 3),
                            number(op, 2),
                            number(op, 1));
                        break;
                    case "setRotateAngle":
                        AdvancedModelBox p = box(op, 4);
                        p.rotateAngleX = number(op, 3);
                        p.rotateAngleY = number(op, 2);
                        p.rotateAngleZ = number(op, 1);
                        break;
                    case "addChild":
                        box(op, 3).addChild(box(op, 1));
                        break;
                }
            }
        }
    }

    private static AbstractInsnNode prev(AbstractInsnNode op, int back) {
        while (back-- > 0) op = op.getPrevious();
        return op;
    }

    private static float number(AbstractInsnNode op, int back) {
        AbstractInsnNode n = prev(op, back);
        int code = n.getOpcode();
        if (code == Opcodes.FLOAD && ((org.objectweb.asm.tree.VarInsnNode) n).var == 1) return 0;
        if (n instanceof LdcInsnNode ldc) return ((Number) ldc.cst).floatValue();
        if (n instanceof IntInsnNode integer) return integer.operand;
        if (code >= Opcodes.ICONST_M1 && code <= Opcodes.ICONST_5) return code - Opcodes.ICONST_0;
        if (code >= Opcodes.FCONST_0 && code <= Opcodes.FCONST_2) return code - Opcodes.FCONST_0;
        throw new IllegalStateException("Expected a constant, got opcode " + code);
    }

    private AdvancedModelBox box(AbstractInsnNode op, int back) {
        return part(((FieldInsnNode) prev(op, back)).name);
    }

    final AdvancedModelBox part(String name) {
        AdvancedModelBox p = boxes.get(name);
        if (p == null) throw new IllegalStateException("Missing part " + name);
        return p;
    }

    @Override
    public Iterable<AdvancedModelBox> getAllParts() {
        return boxes.values();
    }

    @Override
    public Iterable<BasicModelPart> parts() {
        return roots;
    }

    @Override
    public void setupAnim(EntityLivingBase mob, float step, float amount, float age, float yaw, float pitch) {}
}
