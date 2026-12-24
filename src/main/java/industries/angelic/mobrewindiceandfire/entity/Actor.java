package industries.angelic.mobrewindiceandfire.entity;

import net.minecraft.entity.EntityLivingBase;

/**
 * What the original's animation code asks of a mob, under the original's names: the animation it plays and how far it
 * is
 * into standing, sitting or flying. Clips start on the server and reach clients as entity status bytes.
 */
public final class Actor {

    public static final Clip NO_ANIMATION = null;
    public static final Clip ANIMATION_SPEAK = new Clip(), ANIMATION_EAT = new Clip(), ANIMATION_BITE = new Clip(),
        ANIMATION_SCRATCH = new Clip(), ANIMATION_BITE_RIDER = new Clip(), ANIMATION_WING_BLAST = new Clip(),
        ANIMATION_TAIL_WHIP = new Clip(), ANIMATION_JUMPAT = new Clip(), ANIMATION_WATTLESHAKE = new Clip(),
        ANIMATION_PECK = new Clip(), ANIMATION_SHOOT_ARROWS = new Clip(), ANIMATION_STRIKE_HORIZONTAL = new Clip(),
        ANIMATION_STRIKE_VERTICAL = new Clip(), ANIMATION_ROAR = new Clip(), ANIMATION_SCARE = new Clip(),
        ANIMATION_HIT = new Clip(), ANIMATION_SPAWN = new Clip(), ANIMATION_SLASH = new Clip(),
        ANIMATION_SUMMON = new Clip();
    /** Vanilla and Behavioral keep their status bytes below this. */
    private static final int STATUS = 80;

    /** A mob with one. */
    interface Host {

        Actor actor();

        /** Called on both sides for each tick of a clip, from 1. */
        default void act(Clip clip, int tick) {}
    }

    /** Stands in for the enum of hippogryph coats: only the dodo moves differently. */
    public static final class Coat {

        public static final Coat DODO = new Coat();
    }

    /** Empty hands or not, all the pixie model wants to know. */
    public static final class Held {

        public static final Held MAIN_HAND = new Held();
        boolean empty;

        public boolean isEmpty() {
            return empty;
        }
    }

    public float sitProgress, hoverProgress, flyProgress, groundProgress, flapProgress, diveProgress, onLandProgress,
        stareProgress, stoneProgress;
    public int airBorneCounter, tickCount;
    public final ChainBuffer tail_buffer = new ChainBuffer(), roll_buffer = new ChainBuffer(),
        pitch_buffer = new ChainBuffer();
    float partial;
    boolean young, flying, water, ground, dodo;
    final Held held = new Held();
    private final EntityLivingBase mob;
    private final int[] lengths = new int[Clip.ALL.length];
    private Clip clip, entrance;
    private int tick, flapTicks;

    /** Takes pairs of clip and length in ticks. */
    Actor(EntityLivingBase mob, Object... clips) {
        this.mob = mob;
        for (int i = 0; i < clips.length; i += 2) lengths[((Clip) clips[i]).id] = (Integer) clips[i + 1];
    }

    static Actor of(EntityLivingBase mob) {
        if (mob instanceof EntityHippogryph)
            return new Actor(mob, ANIMATION_SPEAK, 15, ANIMATION_EAT, 25, ANIMATION_BITE, 20, ANIMATION_SCRATCH, 25);
        if (mob instanceof EntityHippocampus) return new Actor(mob, ANIMATION_SPEAK, 15);
        if (mob instanceof EntityAmphithere) return new Actor(
            mob,
            ANIMATION_SPEAK,
            10,
            ANIMATION_BITE,
            15,
            ANIMATION_BITE_RIDER,
            15,
            ANIMATION_WING_BLAST,
            30,
            ANIMATION_TAIL_WHIP,
            30);
        if (mob instanceof EntityCockatrice) return new Actor(
            mob,
            ANIMATION_SPEAK,
            10,
            ANIMATION_BITE,
            15,
            ANIMATION_JUMPAT,
            30,
            ANIMATION_WATTLESHAKE,
            20,
            ANIMATION_EAT,
            20);
        if (mob instanceof EntityStymphalianBird)
            return new Actor(mob, ANIMATION_SPEAK, 10, ANIMATION_PECK, 20, ANIMATION_SHOOT_ARROWS, 30);
        if (mob instanceof EntityTrollStatue) {
            Actor stone = new Actor(mob);
            stone.stoneProgress = 20;
            return stone;
        }
        if (mob instanceof EntityTroll) return new Actor(
            mob,
            ANIMATION_SPEAK,
            10,
            ANIMATION_ROAR,
            25,
            ANIMATION_STRIKE_HORIZONTAL,
            20,
            ANIMATION_STRIKE_VERTICAL,
            20);
        if (mob instanceof EntityGhost) return new Actor(mob, ANIMATION_SCARE, 30, ANIMATION_HIT, 10);
        if (mob instanceof EntityDread d) return switch (d.kind) {
            case GHOUL -> new Actor(mob, ANIMATION_SPAWN, 40, ANIMATION_SLASH, 25);
            case BEAST, SCUTTLER -> new Actor(mob, ANIMATION_SPAWN, 40, ANIMATION_BITE, 15);
            case LICH -> new Actor(mob, ANIMATION_SPAWN, 40, ANIMATION_SUMMON, 15);
            default -> new Actor(mob, ANIMATION_SPAWN, 40);
        };
        return new Actor(mob);
    }

    public Clip getAnimation() {
        return clip;
    }

    public int getAnimationTick() {
        return tick;
    }

    public boolean isFlying() {
        return flying;
    }

    public boolean isHovering() {
        return false;
    }

    public boolean isInWater() {
        return water;
    }

    public boolean onGround() {
        return ground;
    }

    public boolean isPixieSitting() {
        return sitProgress > 0;
    }

    public Held getItemInHand(Held hand) {
        return held;
    }

    public Coat getEnumVariant() {
        return dodo ? Coat.DODO : null;
    }

    boolean idle() {
        return clip == null;
    }

    /** Starts a clip from its first tick, whatever was playing. */
    void play(Clip next) {
        if (mob.worldObj.isRemote || lengths[next.id] == 0) return;
        begin(next);
        mob.worldObj.setEntityState(mob, (byte) (STATUS + next.id));
    }

    /** Starts a clip on its first tick in the world, when clients know it. */
    void enter(Clip first) {
        entrance = first;
    }

    /** Starts it unless something else plays. */
    boolean offer(Clip next) {
        if (clip != null) return false;
        play(next);
        return true;
    }

    /** A clip the server started. False for a status that isn't one. */
    boolean hear(byte status) {
        int id = status - STATUS;
        if (id < 0 || id >= Clip.ALL.length || Clip.ALL[id] == null || lengths[id] == 0) return false;
        begin(Clip.ALL[id]);
        return true;
    }

    private void begin(Clip next) {
        clip = next;
        tick = 0;
    }

    /** Once per tick on both sides, before the pose is taken. */
    void update() {
        progress();
        if (entrance != null) {
            play(entrance);
            entrance = null;
        }
        if (clip == null) return;
        if (++tick >= lengths[clip.id]) {
            clip = null;
            tick = 0;
        } else((Host) mob).act(clip, tick);
    }

    /** Poses that build up or wear off a little each tick. */
    private void progress() {
        if (mob instanceof EntityAmphithere snake) {
            double rise = mob.worldObj.isRemote ? mob.posY - mob.lastTickPosY : mob.motionY;
            flapTicks = snake.airborne() && rise > .15 ? 20 : Math.max(0, flapTicks - 1);
            flapProgress = Math.min(10, step(flapProgress, flapTicks > 0, 1));
            diveProgress = step(diveProgress, snake.airborne() && rise < -.1, 1);
            if (snake.airborne()) {
                if (mob.riddenByEntity == null) roll_buffer.turn(mob, 70, 1, 2, .5F);
                else roll_buffer.bend(mob.prevRotationYawHead - mob.rotationYawHead, 40, 1, 2);
                pitch_buffer.follow(mob.rotationPitch, mob.prevRotationPitch);
            }
            tail_buffer.turn(mob, 70, 20, 5, 1);
        } else if (mob instanceof EntityHippocampus) {
            onLandProgress = step(onLandProgress, !mob.isInWater(), 1);
            tail_buffer.turn(mob, 40, 10, 1, 1);
        } else if (mob instanceof EntityCockatrice cock) {
            sitProgress = step(sitProgress, cock.isSitting(), .5F);
            stareProgress = step(stareProgress, cock.gazeTarget() != -1, .5F);
        } else if (mob instanceof EntityPixie pixie) sitProgress = pixie.isSitting() ? 20 : 0;
    }

    static float step(float value, boolean up, float by) {
        return Math.max(0, Math.min(20, value + (up ? by : -by)));
    }

    /** Sets everything a pose reads that the mob can answer at any time. */
    void pose(float partial) {
        this.partial = partial;
        tickCount = mob.ticksExisted;
        young = mob.isChild();
        water = mob.isInWater();
        ground = mob.onGround;
        if (mob instanceof Mount mount) {
            flying = mount.airborne();
            flyProgress = 20 * mount.flightPose(partial);
            groundProgress = 20 - flyProgress;
            sitProgress = 20 * mount.sitPose(partial);
            dodo = mount instanceof EntityHippogryph && mount.variant() == EntityHippogryph.DODO;
        } else if (mob instanceof EntityStymphalianBird bird) {
            flying = bird.isFlying();
            flyProgress = 20 * bird.flightPose(partial);
        }
        held.empty = mob.getHeldItem() == null;
        tail_buffer.at(partial);
        roll_buffer.at(partial);
        pitch_buffer.at(partial);
    }
}
