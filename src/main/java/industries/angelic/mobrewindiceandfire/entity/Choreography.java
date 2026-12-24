package industries.angelic.mobrewindiceandfire.entity;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.util.MathHelper;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import com.google.common.io.ByteStreams;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.entity.JointTable.Joint;

/**
 * Runs the animation methods of the pinned mod's models on our joints. The methods are copied out of the model class
 * into
 * a small class of ours, with the few 1.20 and Citadel types they touch renamed to stand-ins. The helpers here are
 * Citadel's, under the names the methods call.
 */
public abstract class Choreography {

    private static final String MODELS = "com/github/alexthe666/iceandfire/client/model/Model";
    private static final String HERE = "industries/angelic/mobrewindiceandfire/entity/";
    private static final String JOINT = "L" + HERE + "JointTable$Joint;";
    private static final Map<String, String> TYPES = new LinkedHashMap<>();
    private static final Map<String, String> NAMES = new HashMap<>();
    private static final Map<String, Class<?>> LOADED = new HashMap<>();
    static {
        String citadel = "com/github/alexthe666/citadel/", fire = "com/github/alexthe666/iceandfire/";
        TYPES.put(citadel + "client/model/AdvancedModelBox", HERE + "JointTable$Joint");
        TYPES.put(citadel + "client/model/basic/BasicModelPart", HERE + "JointTable$Joint");
        TYPES.put(fire + "client/model/util/HideableModelRenderer", HERE + "JointTable$Joint");
        TYPES.put(citadel + "client/model/ModelAnimator", HERE + "Keyframes");
        TYPES.put(citadel + "animation/IAnimatedEntity", HERE + "Actor");
        TYPES.put(citadel + "animation/Animation", HERE + "Clip");
        TYPES.put(fire + "client/model/IFChainBuffer", HERE + "ChainBuffer");
        TYPES.put(fire + "client/model/util/ChainBuffer", HERE + "ChainBuffer");
        TYPES.put(citadel + "client/model/util/ChainBuffer", HERE + "ChainBuffer");
        TYPES.put(fire + "entity/util/ChainBuffer", HERE + "ChainBuffer");
        TYPES.put(fire + "enums/EnumHippogryphTypes", HERE + "Actor$Coat");
        TYPES.put("net/minecraft/util/Mth", HERE + "Choreography");
        TYPES.put("net/minecraft/world/item/ItemStack", HERE + "Actor$Held");
        TYPES.put("net/minecraft/world/InteractionHand", HERE + "Actor$Held");
        NAMES.put("f_102610_", "young");
        NAMES.put("f_19797_", "tickCount");
        NAMES.put("m_20069_", "isInWater");
        NAMES.put("m_20096_", "onGround");
        NAMES.put("m_21120_", "getItemInHand");
        NAMES.put("m_41619_", "isEmpty");
        NAMES.put("m_14089_", "cos");
        NAMES.put("m_14031_", "sin");
        NAMES.put("m_14036_", "clamp");
    }

    public Keyframes animator = new Keyframes();
    public boolean young;
    private JointTable table;
    private WingSpace wings;
    private float partial;

    /** The animations of a model. */
    static Choreography of(String model, JointTable table) {
        try {
            Class<?> type;
            synchronized (LOADED) {
                type = LOADED.get(model);
                if (type == null) LOADED.put(model, type = load(model));
            }
            Choreography c = (Choreography) type.newInstance();
            c.table = table;
            for (Field f : type.getDeclaredFields()) if (f.getType() == Joint.class) f.set(c, table.part(f.getName()));
            return c;
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError ex) {
            throw new IllegalStateException("Cannot read the animations of " + model, ex);
        }
    }

    /** Poses the joints as the original's setupAnim does. */
    final void perform(Actor actor, WingSpace wings, float stride, float amount, float age, float yaw, float pitch) {
        this.wings = wings;
        partial = actor.partial;
        young = actor.young;
        play(actor, stride, amount, age, yaw, pitch);
    }

    public abstract void play(Actor actor, float stride, float amount, float age, float yaw, float pitch);

    private static Class<?> load(String model) throws IOException {
        String owner = MODELS + model, path = owner + ".class", name = HERE + "Moves" + model;
        ClassNode source = new ClassNode();
        try (InputStream in = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
            if (in == null) throw new IOException("Missing " + path);
            byte[] bytes = ByteStreams.toByteArray(in);
            bytes[7] = Opcodes.V1_8;
            new ClassReader(bytes).accept(source, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        ClassNode out = new ClassNode();
        // Java 5 classes need no stack frames.
        out.visit(Opcodes.V1_5, Opcodes.ACC_PUBLIC, name, null, HERE + "Choreography", null);
        MethodNode init = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, HERE + "Choreography", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        out.methods.add(init);

        Map<String, MethodNode> methods = new HashMap<>();
        MethodNode start = null;
        for (Object o : source.methods) {
            MethodNode m = (MethodNode) o;
            if ((m.access & Opcodes.ACC_BRIDGE) != 0) continue;
            methods.put(m.name + m.desc, m);
            if (m.name.equals("setupAnim")) start = m;
        }
        if (start == null) throw new IOException("No animations in " + path);
        ArrayDeque<MethodNode> open = new ArrayDeque<>();
        java.util.Set<MethodNode> taken = new java.util.LinkedHashSet<>();
        open.add(start);
        java.util.Set<String> joints = new java.util.TreeSet<>();
        while (!open.isEmpty()) {
            MethodNode m = open.poll();
            if (!taken.add(m)) continue;
            for (AbstractInsnNode op = m.instructions.getFirst(); op != null; op = op.getNext()) {
                if (op instanceof MethodInsnNode call && call.owner.equals(owner)) {
                    MethodNode next = methods.get(call.name + call.desc);
                    if (next != null) open.add(next);
                }
                if (op instanceof FieldInsnNode f && f.owner.equals(owner) && rename(f.desc).equals(JOINT))
                    joints.add(f.name);
            }
        }
        for (MethodNode m : taken) {
            rewrite(m, owner, name);
            out.methods.add(m);
        }
        for (String joint : joints) out.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, joint, JOINT, null, null));
        out.methods.add(entry(start, name));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        out.accept(writer);
        return new Loader().define(name.replace('/', '.'), writer.toByteArray());
    }

    private static MethodNode entry(MethodNode target, String name) {
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "play", "(L" + HERE + "Actor;FFFFF)V", null, null);
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitVarInsn(Opcodes.ALOAD, 1);
        for (int i = 2; i <= 6; i++) m.instructions.add(new VarInsnNode(Opcodes.FLOAD, i));
        m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, name, target.name, target.desc, false);
        m.visitInsn(Opcodes.RETURN);
        return m;
    }

    private static void rewrite(MethodNode m, String owner, String name) {
        m.access = Opcodes.ACC_PUBLIC;
        m.desc = rename(m.desc);
        m.signature = null;
        m.exceptions.clear();
        m.visibleAnnotations = m.invisibleAnnotations = null;
        m.visibleParameterAnnotations = m.invisibleParameterAnnotations = null;
        if (m.localVariables != null) m.localVariables.clear();
        for (AbstractInsnNode op = m.instructions.getFirst(); op != null; op = op.getNext()) {
            if (op instanceof MethodInsnNode call) {
                call.owner = call.owner.equals(owner) ? name : rename(call.owner);
                call.name = NAMES.getOrDefault(call.name, call.name);
                call.desc = rename(call.desc);
                if (call.itf) {
                    call.itf = false;
                    call.setOpcode(Opcodes.INVOKEVIRTUAL);
                }
            } else if (op instanceof FieldInsnNode f) {
                f.owner = f.owner.equals(owner) ? name : rename(f.owner);
                f.name = NAMES.getOrDefault(f.name, f.name);
                f.desc = rename(f.desc);
            } else if (op instanceof TypeInsnNode t) t.desc = rename(t.desc);
        }
    }

    private static String rename(String text) {
        for (Map.Entry<String, String> e : TYPES.entrySet()) text = text.replace(e.getKey(), e.getValue());
        return text.replaceAll("com/github/alexthe666/iceandfire/entity/Entity[A-Za-z]+", HERE + "Actor");
    }

    private static final class Loader extends ClassLoader {

        Loader() {
            super(Choreography.class.getClassLoader());
        }

        Class<?> define(String name, byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }

    public final void resetToDefaultPose() {
        table.resetToDefaultPose();
    }

    public static float cos(float a) {
        return MathHelper.cos(a);
    }

    public static float sin(float a) {
        return MathHelper.sin(a);
    }

    public static float clamp(float v, float min, float max) {
        return MathHelper.clamp_float(v, min, max);
    }

    public final void rotate(Keyframes k, Joint b, float x, float y, float z) {
        k.rotate(b, rad(x), rad(y), rad(z));
    }

    public final void rotateMinus(Keyframes k, Joint b, float x, float y, float z) {
        k.rotate(b, rad(x) - b.defaultRotationX, rad(y) - b.defaultRotationY, rad(z) - b.defaultRotationZ);
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    public final void progressRotation(Joint b, float progress, float x, float y, float z) {
        progressRotationInterp(b, progress, x, y, z, 20);
    }

    public final void progressRotationInterp(Joint b, float progress, float x, float y, float z, float max) {
        progressRotationPrev(
            b,
            progress * 20 / max,
            x - b.defaultRotationX,
            y - b.defaultRotationY,
            z - b.defaultRotationZ);
    }

    public final void progressRotationPrev(Joint b, float progress, float x, float y, float z) {
        b.rotateAngleX += progress * x / 20;
        b.rotateAngleY += progress * y / 20;
        b.rotateAngleZ += progress * z / 20;
    }

    public final void progressPosition(Joint b, float progress, float x, float y, float z) {
        progressPositionPrev(b, progress, x - b.defaultPositionX, y - b.defaultPositionY, z - b.defaultPositionZ);
    }

    public final void progressPositionPrev(Joint b, float progress, float x, float y, float z) {
        b.rotationPointX += progress * x / 20;
        b.rotationPointY += progress * y / 20;
        b.rotationPointZ += progress * z / 20;
    }

    public final void progressPositionInterp(Joint b, float progress, float x, float y, float z, float max) {
        progressPositionPrev(b, progress * 20 / max, x, y, z);
    }

    public final void faceTarget(float yaw, float pitch, float divisor, Joint... boxes) {
        table.faceTarget(yaw, pitch, divisor, boxes);
    }

    private static float wave(float speed, float degree, boolean invert, float offset, float weight, float at,
        float amount) {
        float turn = MathHelper.cos(at * speed + offset) * degree * amount + weight * amount;
        return invert ? -turn : turn;
    }

    public final void walk(Joint b, float speed, float degree, boolean invert, float offset, float weight, float at,
        float amount) {
        b.rotateAngleX += wave(speed, degree, invert, offset, weight, at, amount);
    }

    public final void swing(Joint b, float speed, float degree, boolean invert, float offset, float weight, float at,
        float amount) {
        b.rotateAngleY += wave(speed, degree, invert, offset, weight, at, amount);
    }

    public final void flap(Joint b, float speed, float degree, boolean invert, float offset, float weight, float at,
        float amount) {
        b.rotateAngleZ += grounded(b, degree * amount, wave(speed, degree, invert, offset, weight, at, amount));
    }

    /** Over a floor a wing beats shallower on its way down. Up is negative on the left and positive on the right. */
    private float grounded(Joint b, float reach, float turn) {
        if (wings == null || !b.boxName.startsWith("Wing")) return turn;
        int side = b.boxName.startsWith("WingL") ? 0 : 1;
        float up = side == 0 ? -Math.abs(reach) : Math.abs(reach);
        return turn + wings.ground(side, partial) * .56F * (up - turn);
    }

    public final void bob(Joint b, float speed, float degree, boolean bounce, float at, float amount) {
        float wave = MathHelper.sin(at * speed) * amount * degree;
        b.rotationPointY += bounce ? -Math.abs(wave) : wave - amount * degree;
    }

    private static float chain(Joint[] boxes, float speed, float degree, double root, float at, float amount, int i) {
        float offset = (float) (root * Math.PI / (2 * boxes.length));
        return MathHelper.cos(at * speed + offset * i) * amount * degree;
    }

    public final void chainSwing(Joint[] boxes, float speed, float degree, double root, float at, float amount) {
        for (int i = 0; i < boxes.length; i++)
            boxes[i].rotateAngleY += chain(boxes, speed, degree, root, at, amount, i);
    }

    public final void chainWave(Joint[] boxes, float speed, float degree, double root, float at, float amount) {
        for (int i = 0; i < boxes.length; i++)
            boxes[i].rotateAngleX += chain(boxes, speed, degree, root, at, amount, i);
    }

    public final void chainFlap(Joint[] boxes, float speed, float degree, double root, float at, float amount) {
        for (int i = 0; i < boxes.length; i++) boxes[i].rotateAngleZ += grounded(
            boxes[i],
            degree * amount,
            chain(boxes, speed, degree, root, at, amount, i));
    }
}
