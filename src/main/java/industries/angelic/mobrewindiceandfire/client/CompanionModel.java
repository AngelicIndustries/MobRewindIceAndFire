package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.entity.EntityLivingBase;

import industries.angelic.mobrewindiceandfire.entity.CreaturePose;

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
        if (living instanceof industries.angelic.mobrewindiceandfire.entity.EntityTroll
            || living instanceof industries.angelic.mobrewindiceandfire.entity.EntityTrollStatue)
            part("log1").showModel = living instanceof industries.angelic.mobrewindiceandfire.entity.EntityTroll;
    }

    void pixie(float age, boolean sitting, boolean holding) {
        pose.resetToDefaultPose();
        pose.pixie(age, sitting, holding);
        apply(pose);
    }
}
