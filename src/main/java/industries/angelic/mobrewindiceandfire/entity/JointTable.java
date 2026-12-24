package industries.angelic.mobrewindiceandfire.entity;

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

import com.google.common.io.ByteStreams;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;

/** Read the pinned models' literal box and joint tables without loading any 1.20 classes. */
public class JointTable {

    public static final class Joint {

        public final int u, v;
        public String boxName;
        public boolean mirror;
        public Joint parent;
        public final List<float[]> cubes = new ArrayList<>();
        public float rotationPointX, rotationPointY, rotationPointZ, rotateAngleX, rotateAngleY, rotateAngleZ;
        private final float[] rest = new float[6];
        // The names the original's animation code uses.
        public float defaultRotationX, defaultRotationY, defaultRotationZ, defaultPositionX, defaultPositionY,
            defaultPositionZ;
        /** Written by the amphithere's animation, but Citadel never draws it. */
        public float offsetZ;
        public float scaleX = 1, scaleY = 1, scaleZ = 1;
        public boolean scaleChildren, showModel = true;
        private final JointFrame frame = new JointFrame();
        private JointFrame scaled;

        private Joint(int u, int v) {
            this.u = u;
            this.v = v;
        }

        public void setScale(float x, float y, float z) {
            scaleX = x;
            scaleY = y;
            scaleZ = z;
        }

        public void setShouldScaleChildren(boolean value) {
            scaleChildren = value;
        }

        public void setPos(float x, float y, float z) {
            rotationPointX = x;
            rotationPointY = y;
            rotationPointZ = z;
        }

        private void addBox(float... dimensions) {
            cubes.add(dimensions);
        }

        private void addChild(Joint child) {
            child.parent = this;
        }

        private void remember() {
            rest[0] = rotationPointX;
            rest[1] = rotationPointY;
            rest[2] = rotationPointZ;
            rest[3] = rotateAngleX;
            rest[4] = rotateAngleY;
            rest[5] = rotateAngleZ;
            defaultPositionX = rotationPointX;
            defaultPositionY = rotationPointY;
            defaultPositionZ = rotationPointZ;
            defaultRotationX = rotateAngleX;
            defaultRotationY = rotateAngleY;
            defaultRotationZ = rotateAngleZ;
        }

        /** Of the resting pose: its place in 0 to 2, its angles in 3 to 5. */
        float rest(int i) {
            return rest[i];
        }

        private void reset() {
            setPos(rest[0], rest[1], rest[2]);
            rotateAngleX = rest[3];
            rotateAngleY = rest[4];
            rotateAngleZ = rest[5];
        }

        private void place(JointFrame root) {
            frame.joint(
                parent == null ? root : parent.children(),
                rotationPointX,
                rotationPointY,
                rotationPointZ,
                rotateAngleX,
                rotateAngleY,
                rotateAngleZ);
            if (scaleX != 1 || scaleY != 1 || scaleZ != 1) {
                if (scaled == null) scaled = new JointFrame();
                scaled.scale(frame, scaleX, scaleY, scaleZ);
            } else scaled = null;
        }

        private JointFrame children() {
            return scaleChildren && scaled != null ? scaled : frame;
        }

        void hit(HitPart part) {
            float[] c = cubes.get(0);
            double dx = c[3] * .5, dy = c[4] * .5, dz = c[5] * .5;
            (scaled == null ? frame : scaled).box(part, c[0] + dx, c[1] + dy, c[2] + dz, dx + .55, dy + .55, dz + .55);
        }
    }

    public int texWidth, texHeight;
    public final Map<String, Joint> boxes = new LinkedHashMap<>();
    private final List<Joint> order = new ArrayList<>();
    private final JointFrame root = new JointFrame();

    public JointTable(String name, int count) {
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
            int roots = 0;
            for (Joint b : boxes.values()) {
                if (b.parent == null) roots++;
                b.remember();
                order(b);
            }
            int expectedRoots = name.startsWith("Cockatrice") ? 3 : name.equals("DreadLichSkull") ? 2 : 1;
            if (count > 0 && boxes.size() != count || roots != expectedRoots) throw new IOException(
                "Unexpected " + name + " skeleton with " + boxes.size() + " parts and " + roots + " roots");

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
                            Joint b = new Joint((int) number(op, 3), (int) number(op, 2));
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
                        Joint p = box(op, 4);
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

    private Joint box(AbstractInsnNode op, int back) {
        return part(((FieldInsnNode) prev(op, back)).name);
    }

    final Joint part(String name) {
        Joint p = boxes.get(name);
        if (p == null) throw new IllegalStateException("Missing part " + name);
        return p;
    }

    private void order(Joint b) {
        if (order.contains(b)) return;
        if (b.parent != null) order(b.parent);
        order.add(b);
    }

    public void resetToDefaultPose() {
        for (Joint b : order) b.reset();
    }

    void place(EntityLivingBase mob, float scale) {
        root.root(mob, mob.renderYawOffset, scale, 0, 0);
        for (Joint b : order) b.place(root);
    }

    protected void faceTarget(float yaw, float pitch, float divisor, Joint... parts) {
        for (Joint b : parts) {
            b.rotateAngleY += (float) Math.toRadians(yaw) / (divisor * parts.length);
            b.rotateAngleX += (float) Math.toRadians(pitch) / (divisor * parts.length);
        }
    }
}
