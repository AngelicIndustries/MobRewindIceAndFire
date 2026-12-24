package industries.angelic.mobrewindiceandfire.entity;

/** One of the original's named animations. How long it runs is up to the mob. */
public final class Clip {

    static final Clip[] ALL = new Clip[32];
    private static int count;
    final int id;

    Clip() {
        ALL[id = count++] = this;
    }
}
