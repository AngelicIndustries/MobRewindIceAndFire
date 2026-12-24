package industries.angelic.mobrewindiceandfire.client;

import java.util.Map;

import net.minecraft.entity.Entity;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;

import industries.angelic.mobrewindiceandfire.entity.BodyPose;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon;

final class TabulaPoses extends TabulaModel {

    private final BodyPose body;

    TabulaPoses(String type) {
        super(
            BodyPose.of(type)
                .model());
        body = BodyPose.of(type);
    }

    @Override
    public void setupAnim(Entity entity, float stride, float amount, float age, float yaw, float pitch) {
        body.animate(entity, stride, amount, age, yaw, pitch);
        for (Map.Entry<String, AdvancedModelBox> entry : getCubes().entrySet()) {
            AdvancedModelBox cube = entry.getValue();
            float[] v = body.bone(entry.getKey()).pose;
            cube.setPos(v[0], v[1], v[2]);
            cube.rotateAngleX = v[3];
            cube.rotateAngleY = v[4];
            cube.rotateAngleZ = v[5];
        }
        if (entity instanceof EntityIafDragon d) getCube("BodyUpper").rotateAngleZ += d.roll(age - d.ticksExisted);
        if (entity instanceof EntityIafDragon d) DragonLegs.apply(this, d, age - d.ticksExisted);
    }
}
