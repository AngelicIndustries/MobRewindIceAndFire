package industries.angelic.mobrewindiceandfire.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.EntityLivingBase;

import com.github.alexthe666.citadel.client.model.AdvancedEntityModel;
import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.basic.BasicModelPart;

import industries.angelic.mobrewindiceandfire.entity.JointTable;
import industries.angelic.mobrewindiceandfire.entity.JointTable.Joint;

class CitadelRig extends AdvancedEntityModel<EntityLivingBase> {

    private final Map<String, AdvancedModelBox> boxes = new LinkedHashMap<>();
    private final List<BasicModelPart> roots = new ArrayList<>();

    CitadelRig(String name, int count) {
        this(new JointTable(name, count));
    }

    CitadelRig(JointTable table) {
        texWidth = table.texWidth;
        texHeight = table.texHeight;
        for (Joint b : table.boxes.values()) {
            AdvancedModelBox box = new AdvancedModelBox(this, b.u, b.v);
            box.boxName = b.boxName;
            box.mirror = b.mirror;
            boxes.put(b.boxName, box);
            for (float[] c : b.cubes) {
                if (c.length == 9) box.addBox(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8]);
                else box.addBox(c[0], c[1], c[2], c[3], c[4], c[5], c[6]);
            }
        }
        for (Joint b : table.boxes.values()) {
            if (b.parent == null) roots.add(part(b.boxName));
            else part(b.parent.boxName).addChild(part(b.boxName));
        }
        apply(table);
        updateDefaultPose();
    }

    final void apply(JointTable table) {
        for (Joint b : table.boxes.values()) {
            AdvancedModelBox box = part(b.boxName);
            box.setPos(b.rotationPointX, b.rotationPointY, b.rotationPointZ);
            box.rotateAngleX = b.rotateAngleX;
            box.rotateAngleY = b.rotateAngleY;
            box.rotateAngleZ = b.rotateAngleZ;
            box.setScale(b.scaleX, b.scaleY, b.scaleZ);
            box.setShouldScaleChildren(b.scaleChildren);
            box.showModel = b.showModel;
        }
    }

    final AdvancedModelBox part(String name) {
        AdvancedModelBox p = boxes.get(name);
        if (p == null) throw new IllegalStateException("Missing part " + name);
        return p;
    }

    /** The boxes from the root to one, in order. */
    final List<AdvancedModelBox> chain(String name) {
        List<AdvancedModelBox> list = new ArrayList<>();
        for (AdvancedModelBox box = part(name); box != null; box = box.getParent()) list.add(0, box);
        return list;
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
