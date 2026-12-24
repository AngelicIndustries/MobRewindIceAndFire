package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.entity.EntityLivingBase;

import industries.angelic.mobrewindiceandfire.entity.CreaturePose;
import industries.angelic.mobrewindiceandfire.entity.EntityAmphithere;

final class CompanionModel extends CitadelRig {

    private final CreaturePose pose;

    CompanionModel(String name, int size) {
        this(new CreaturePose(name, size));
    }

    private CompanionModel(CreaturePose pose) {
        super(pose);
        this.pose = pose;
    }

    @Override
    public void setupAnim(EntityLivingBase living, float stride, float amount, float age, float yaw, float pitch) {
        pose.setupAnim(living, stride, amount, age, yaw, pitch);
        apply(pose);
        if (living instanceof EntityAmphithere snake)
            part("BodyUpper").rotateAngleZ += snake.roll(age - snake.ticksExisted);
    }

    void pixie(float age, boolean sitting) {
        pose.pixie(age, sitting);
        apply(pose);
    }
}
