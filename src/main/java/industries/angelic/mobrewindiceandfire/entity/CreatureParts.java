package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/** Extra targets outside the walking box. Keep the same slots as young animals grow. */
final class CreatureParts {

    private static final ThreadLocal<Map<String, CreaturePose>> POSES = ThreadLocal.withInitial(HashMap::new);
    private static final String WINGS = " WingL WingL2 WingL3 WingR WingR2 WingR3";
    private static final String LEGS = " legBottomR1 legBottomR1_1 legBottomR2 legBottomR2_1 legBottomR3 legBottomR3_1"
        + " legMidR1_1 legMidR2 legMidR2_1 legMidR3 legMidR3_1";
    private final String model;
    private final float scale;
    final HitPart[] parts;
    AxisAlignedBB bounds;
    final TerrainClearance clearance;
    private final RestPose rest = new RestPose();

    static CreatureParts create(EntityLivingBase mob) {
        if (mob instanceof EntityAmphithere) return new CreatureParts(
            mob,
            "Amphithere",
            2,
            "Neck1 Neck2 Neck3 Head HeadFront Beak Jaw BodyLower Tail1 Tail2 Tail3 Tail4 Club TailL1 TailL2 TailR1 TailR2"
                + WINGS);
        if (mob instanceof EntityHippogryph)
            return new CreatureParts(mob, "Hippogryph", 1.2F, "Neck Head Beak BeakTip Jaw Tail2 Tail3" + WINGS);
        if (mob instanceof EntityHippocampus) return new CreatureParts(
            mob,
            "Hippocampus",
            1,
            "Neck Head TopJaw BottomJaw Tail_1 Tail_2 Tail_3 FlukeL FlukeR");
        if (mob instanceof EntityCockatrice) return new CreatureParts(
            mob,
            "Cockatrice",
            1,
            "neck neck2 head upperJaw lowerJaw tail1 tail2 tail3 tail4 TailPlume Comb1");
        if (mob instanceof EntityStymphalianBird) return new CreatureParts(
            mob,
            "StymphalianBird",
            .75F,
            "Neck1 Neck2 HeadBase HeadFront Jaw TailL1 TailR1" + WINGS);
        if (mob instanceof EntityMyrmex m) {
            String name = switch (m.caste) {
                case ROYAL, SWARMER -> "Royal";
                case SOLDIER -> "Soldier";
                case SENTINEL -> "Sentinel";
                case QUEEN -> "Queen";
                case WORKER -> "Worker";
            };
            String body = "Neck1 HeadBase MandibleL MandibleR Body1 Body3 Tail1 Tail2 Stinger ";
            String tail = switch (m.caste) {
                case SENTINEL -> "Tail3 Tail4 Tail5 Tail6 Tail7 Tail8 Tail9";
                case QUEEN -> "Body4 Body5 Tail3";
                case ROYAL, SWARMER -> "Body4 Body5 wingL wingL2 wingR wingR2";
                default -> "Body4 Body5";
            };
            return new CreatureParts(mob, "Myrmex" + name, m.caste.scale, body + tail + LEGS + " legMidR1");
        }
        if (mob instanceof EntityDread d) {
            String boxes = switch (d.kind) {
                case BEAST -> "Neck1 HeadBase HeadFront Jaw Body LowerBody Tail Tail2 Tail3";
                case SCUTTLER -> "Neck1 HeadBase Body1 Body2 Body3 Body4 Body5 Tail1 Tail2 palpMidL1 palpMidR1" + LEGS
                    + " legMidR1_2";
                default -> "head armLeft armRight";
            };
            float scale = switch (d.kind) {
                case LICH, KNIGHT, THRALL -> .95F;
                default -> 1;
            };
            return new CreatureParts(mob, "Dread" + d.kind.model, scale, boxes);
        }
        if (mob instanceof EntityTroll || mob instanceof EntityTrollStatue)
            return new CreatureParts(mob, "Troll", 1, "head nose nose2 leftarm leftarm2 rightarm rightarm2");
        if (mob instanceof EntityDreadHorse) return new CreatureParts(mob, "Horse", 1, "neck head tail");
        return null;
    }

    private CreatureParts(EntityLivingBase owner, String model, float scale, String names) {
        this.model = model;
        this.scale = scale;
        String[] boxes = names.split(" ");
        parts = new HitPart[boxes.length];
        // Only the central chain of a long body can stop movement. Keep the mobile limbs free.
        int count = switch (model) {
            case "Amphithere" -> 13;
            case "Hippogryph", "Hippocampus" -> 7;
            case "Cockatrice", "DreadBeast" -> 9;
            case "Horse" -> 3;
            case "MyrmexQueen" -> 12;
            case "MyrmexSentinel" -> 16;
            default -> 0;
        };
        clearance = count == 0 ? null : new TerrainClearance(parts, count);
        for (int i = 0; i < boxes.length; i++) parts[i] = new HitPart((HitPart.Owner) owner, boxes[i]);
    }

    private static final String[] LARVA = { "Neck1", "HeadBase", "Body1", "Body2", "Body3", "Body4", "Body5", "Body4_1",
        "Body4_2", "Body5_1" };
    private static final String[] PUPA = { "Neck1", "HeadBase", "Body1", "Body2", "Body3", "Body4", "Body5", "Tail1",
        "Tail2", "Stinger" };

    void place(net.minecraft.entity.EntityLiving mob) {
        if (clearance != null) clearance.turn(mob);
        boolean resting = rest.kept(mob, 0);
        if (bounds != null && (resting && mob instanceof EntityTrollStatue || RestPose.skips(mob, resting))) return;
        pose(mob);
    }

    private void pose(net.minecraft.entity.EntityLiving mob) {
        project(mob);
        rest.placed(mob, 0);
        // One union per pose lets unrelated movement queries skip the entire rig.
        if (bounds == null) bounds = parts[0].boundingBox.copy();
        else bounds.setBB(parts[0].boundingBox);
        for (int i = 1; i < parts.length; i++) {
            AxisAlignedBB box = parts[i].boundingBox;
            bounds.setBounds(
                Math.min(bounds.minX, box.minX),
                Math.min(bounds.minY, box.minY),
                Math.min(bounds.minZ, box.minZ),
                Math.max(bounds.maxX, box.maxX),
                Math.max(bounds.maxY, box.maxY),
                Math.max(bounds.maxZ, box.maxZ));
        }
        if (clearance != null) clearance.remember(mob);
    }

    private double atX, atY, atZ;
    private float yaw;
    private int posed;

    /**
     * For crowds on the server: poses the boxes only every fourth tick, and in between moves them along with the mob. A
     * step's worth of leg swing makes no difference to what a blow hits.
     */
    void follow(net.minecraft.entity.EntityLiving mob) {
        if (clearance != null) {
            place(mob);
            return;
        }
        posed++;
        if (bounds == null || posed >= 4 || Math.abs(MathHelper.wrapAngleTo180_float(mob.renderYawOffset - yaw)) > 10) {
            // Spread a colony spawned at once over the ticks.
            posed = bounds == null ? mob.getEntityId() % 4 : 0;
            yaw = mob.renderYawOffset;
            pose(mob);
        } else {
            double x = mob.posX - atX, y = mob.posY - atY, z = mob.posZ - atZ;
            if (x != 0 || y != 0 || z != 0) {
                for (HitPart part : parts) if (part.active) part.shift(x, y, z);
                bounds.offset(x, y, z);
            }
        }
        atX = mob.posX;
        atY = mob.posY;
        atZ = mob.posZ;
    }

    private void project(EntityLivingBase mob) {
        if (mob instanceof EntityDreadHorse) {
            horse(mob);
            return;
        }
        String type = model;
        float size = scale;
        String[] brood = null;
        if (mob instanceof EntityMyrmex m && m.isChild()) {
            type = m.stage() == 0 ? "MyrmexLarva" : "MyrmexPupa";
            brood = m.stage() == 0 ? LARVA : PUPA;
            size *= m.stage() == 0 ? .5F : 2F / 3;
        } else if (mob instanceof EntityDread d) size *= d.size();
        else if (mob.isChild()) {
            size = CreaturePose.scale(mob, size);
            if (mob instanceof EntityCockatrice) type = "CockatriceChick";
        }
        CreaturePose pose = POSES.get()
            .computeIfAbsent(type, n -> new CreaturePose(n, 0));
        pose.setupAnim(
            mob,
            mob.limbSwing,
            mob.limbSwingAmount,
            mob.ticksExisted + 1,
            MathHelper.wrapAngleTo180_float(mob.rotationYawHead - mob.renderYawOffset),
            mob.rotationPitch);
        pose.place(mob, size);
        for (int i = 0; i < parts.length; i++) {
            HitPart part = parts[i];
            String name = brood == null ? part.field_146032_b : i < brood.length ? brood[i] : null;
            JointTable.Joint b = pose.boxes.get(name);
            if (b != null && !b.cubes.isEmpty()) b.hit(part);
            else part.active = false;
        }
    }

    // The horse uses the custom 64x64 rig in DreadRenderer.
    private void horse(EntityLivingBase mob) {
        JointFrame root = new JointFrame(), neck = new JointFrame();
        root.root(mob, mob.renderYawOffset, 1, 0, 0);
        neck.joint(
            root,
            0,
            4,
            -12,
            .52 + mob.rotationPitch * .01,
            MathHelper.clamp_float(mob.rotationYawHead - mob.renderYawOffset, -40, 40) * .01745,
            0);
        neck.box(parts[0], 0, 0, 1.5, 2.5, 6, 3.5);
        neck.box(parts[1], 0, -8, -1, 3, 4, 6);
        root.box(parts[2], 0, 11, 15, 2, 7, 6);
    }
}
