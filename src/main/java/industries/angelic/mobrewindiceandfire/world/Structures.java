package industries.angelic.mobrewindiceandfire.world;

import static net.minecraftforge.common.BiomeDictionary.Type.*;
import static net.minecraftforge.common.BiomeDictionary.isBiomeOfType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;

import com.github.bsideup.jabel.Desugar;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.block.OceanEncounter;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/**
 * Chooses where the large structures stand, from the world seed alone, and stamps the part of each that falls into the
 * columns a chunk may populate.
 */
public final class Structures implements IWorldGenerator {

    public enum Kind {

        DEN(58),
        ROOST(40),
        HYDRA_CAVE(20),
        MAUSOLEUM(32),
        GRAVEYARD(26);

        /** Blocks from the center to the farthest column it may change, window included. */
        final int reach;

        Kind(int reach) {
            this.reach = reach;
        }

        boolean enabled() {
            return switch (this) {
                case DEN -> Content.dragonDens;
                case ROOST -> Content.dragonRoosts;
                case HYDRA_CAVE -> Content.hydraLairs;
                case MAUSOLEUM -> Content.mausoleums;
                case GRAVEYARD -> Content.graveyards;
            } && chance() > 0;
        }

        int chance() {
            return switch (this) {
                case DEN -> Config.denChance;
                case ROOST -> Config.roostChance;
                case HYDRA_CAVE -> Config.hydraChance;
                case MAUSOLEUM -> Config.mausoleumChance;
                case GRAVEYARD -> Config.graveyardChance;
            };
        }

        /** These keep their distance from each other: dens among dens, the rest among all others. */
        boolean dangerous() {
            return this == DEN || this == ROOST || this == HYDRA_CAVE;
        }

        boolean avoids(Kind other) {
            return dangerous() && other.dangerous() && (this == DEN) == (other == DEN);
        }
    }

    @Desugar
    private record Site(Kind kind, int x, int z) {}

    /** What was worked out for one world. All of it can be worked out again. */
    private static final class Plans {

        final Map<Site, Optional<Canvas>> canvases = new Recent<>(12);
        final Map<Site, Boolean> chosen = new Recent<>(4096);
    }

    private static final class Recent<K, V> extends LinkedHashMap<K, V> {

        private final int limit;

        Recent(int limit) {
            super(16, .75F, true);
            this.limit = limit;
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
            return size() > limit;
        }
    }

    private static final Map<World, Plans> PLANS = new WeakHashMap<>();

    private Structures() {}

    public static void register() {
        Structures structures = new Structures();
        GameRegistry.registerWorldGenerator(structures, 21);
        MinecraftForge.TERRAIN_GEN_BUS.register(structures);
    }

    @Override
    public void generate(Random unused, int cx, int cz, World w, IChunkProvider generator, IChunkProvider provider) {
        if (w.provider.dimensionId != 0 || !w.getWorldInfo()
            .isMapFeaturesEnabled()) return;
        Plans plans = PLANS.computeIfAbsent(w, k -> new Plans());
        for (Kind kind : Kind.values()) {
            if (!kind.enabled()) continue;
            int reach = (kind.reach + 15) / 16;
            for (int i = -reach; i <= reach; i++) for (int k = -reach; k <= reach; k++) {
                Site site = new Site(kind, cx + i, cz + k);
                if (!candidate(w, site) || !chosen(w, plans, site)) continue;
                Optional<Canvas> canvas = plans.canvases.get(site);
                if (canvas == null) {
                    canvas = Optional.ofNullable(draw(w, Canvas.pristine(generator), site));
                    plans.canvases.put(site, canvas);
                }
                // Only the columns around the corner of four loaded chunks are safe to change.
                if (canvas.isPresent()) canvas.get()
                    .stamp(cx * 16 + 8, cz * 16 + 8, cx * 16 + 23, cz * 16 + 23);
            }
        }
    }

    /** No lake or dungeon breaks into a structure that already stands. */
    @SubscribeEvent
    public void keepOut(PopulateChunkEvent.Populate event) {
        switch (event.type) {
            case LAKE, LAVA, DUNGEON -> {
                if (near(event.world, event.chunkX, event.chunkZ)) event.setResult(Event.Result.DENY);
            }
            default -> {}
        }
    }

    /** Springs would run in from the next chunk, and stay when that chunk's part covers them. */
    @SubscribeEvent
    public void keepDry(DecorateBiomeEvent.Decorate event) {
        if (event.type == DecorateBiomeEvent.Decorate.EventType.LAKE
            && near(event.world, event.chunkX >> 4, event.chunkZ >> 4)) event.setResult(Event.Result.DENY);
    }

    /** Whether a structure stands within the 32 blocks a chunk's lakes may fill. */
    private static boolean near(World w, int cx, int cz) {
        if (w.isRemote || w.provider.dimensionId != 0
            || !w.getWorldInfo()
                .isMapFeaturesEnabled())
            return false;
        Plans plans = PLANS.computeIfAbsent(w, k -> new Plans());
        for (Kind kind : Kind.values()) {
            if (!kind.enabled()) continue;
            for (int i = -4; i <= 5; i++) for (int k = -4; k <= 5; k++) {
                int dx = i < 0 ? -16 * i - 8 : 16 * i - 23, dz = k < 0 ? -16 * k - 8 : 16 * k - 23;
                Site site = new Site(kind, cx + i, cz + k);
                if (Math.max(dx, dz) <= kind.reach && candidate(w, site) && chosen(w, plans, site)) return true;
            }
        }
        return false;
    }

    private static long roll(World w, Site s) {
        return Canvas.mix(
            w.getSeed() + s.kind.ordinal() * 7046029254386353131L
                ^ Canvas.mix(s.x * 341873128712L + s.z * 132897987541L));
    }

    /** Mausoleums and graveyards get one place in each square of chunks, the others a chance in every chunk. */
    private static boolean candidate(World w, Site s) {
        if (s.kind.dangerous()) return Long.remainderUnsigned(roll(w, s), s.kind.chance()) == 0;
        int side = Math.max(1, (int) Math.round(Math.sqrt(s.kind.chance())));
        int spread = Math
            .max(1, side - side * (s.kind == Kind.MAUSOLEUM ? 12 : 8) / (s.kind == Kind.MAUSOLEUM ? 32 : 28));
        int a = Math.floorDiv(s.x, side), b = Math.floorDiv(s.z, side);
        long roll = roll(w, new Site(s.kind, a, b));
        return s.x == a * side + (int) Long.remainderUnsigned(roll, spread)
            && s.z == b * side + (int) Long.remainderUnsigned(roll >>> 24, spread);
    }

    private static boolean suits(World w, Site s) {
        int x = s.x * 16 + 16, z = s.z * 16 + 16;
        if (s.kind.dangerous() && OceanEncounter.nearSpawn(w, x, z)) return false;
        BiomeGenBase b = w.getWorldChunkManager()
            .getBiomeGenAt(x, z);
        boolean water = isBiomeOfType(b, OCEAN) || isBiomeOfType(b, RIVER);
        return switch (s.kind) {
            case DEN, ROOST -> {
                Element e = water ? null : element(b);
                yield e != null && Content.dragon(e);
            }
            case HYDRA_CAVE -> Habitat.swamp(b);
            case MAUSOLEUM -> !water && isBiomeOfType(b, SNOWY) && !isBiomeOfType(b, WET);
            case GRAVEYARD -> !water && !isBiomeOfType(b, BEACH);
        };
    }

    /** The dragons of a biome, or null where none settle. */
    public static Element element(BiomeGenBase b) {
        if (isBiomeOfType(b, JUNGLE) || isBiomeOfType(b, MESA) || isBiomeOfType(b, SAVANNA)) return Element.LIGHTNING;
        if (isBiomeOfType(b, COLD) || isBiomeOfType(b, SNOWY)) return Element.ICE;
        return isBiomeOfType(b, HOT) || isBiomeOfType(b, PLAINS) && !isBiomeOfType(b, WET) && !isBiomeOfType(b, FOREST)
            ? Element.FIRE
            : null;
    }

    /** Of two that are too close, the one with the higher roll stands, in whatever order the chunks appear. */
    private static boolean chosen(World w, Plans plans, Site s) {
        Boolean known = plans.chosen.get(s);
        if (known != null) return known;
        boolean stands = suits(w, s) && !(s.kind.dangerous() && crowded(w, plans, s));
        plans.chosen.put(s, stands);
        return stands;
    }

    /** Whether one of these belongs around the corner that this chunk shares with its south-east neighbor. */
    public static boolean stands(World w, Kind kind, int cx, int cz) {
        Site site = new Site(kind, cx, cz);
        return kind.enabled() && candidate(w, site) && chosen(w, PLANS.computeIfAbsent(w, k -> new Plans()), site);
    }

    private static boolean crowded(World w, Plans plans, Site s) {
        int apart = Config.dangerSeparation, reach = apart / 16;
        long roll = roll(w, s);
        for (Kind kind : Kind.values()) {
            if (!s.kind.avoids(kind) || !kind.enabled()) continue;
            for (int i = -reach; i <= reach; i++) for (int k = -reach; k <= reach; k++) {
                Site other = new Site(kind, s.x + i, s.z + k);
                if (other.equals(s) || 256 * (i * i + k * k) > apart * apart || !candidate(w, other)) continue;
                if (roll(w, other) > roll && chosen(w, plans, other)) return true;
            }
        }
        return false;
    }

    private static Canvas draw(World w, Canvas.Ground ground, Site s) {
        int x = s.x * 16 + 16, z = s.z * 16 + 16;
        Random r = new Random(roll(w, s));
        // Read the ground through an empty drawing.
        int top = new Canvas(w, ground, r, x, 1, z, 0, 0, 0).surface(x, z);
        BiomeGenBase b = w.getWorldChunkManager()
            .getBiomeGenAt(x, z);
        if (s.kind != Kind.DEN) {
            Block under = ground.block(x, top - 1, z);
            boolean wet = under.getMaterial()
                .isLiquid();
            if (top < 8 || wet && s.kind != Kind.HYDRA_CAVE || top + 24 >= Habitat.ceiling(w)) return null;
            return build(w, ground, r, x, top, z, s.kind, element(b));
        }
        int y = Habitat.terrainShift(w) + 17 + r.nextInt(9);
        // The roof must stay under dry land and the sea floor alike.
        for (int i = -24; i <= 24; i += 12) for (int k = -24; k <= 24; k += 12)
            for (int h = y + 14; h <= y + 26; h += 4) if (!ground.block(x + i, h, z + k)
                .getMaterial()
                .isSolid()) {
                    if (h < y + 20 && ground.block(x + i, h, z + k)
                        .getMaterial()
                        .isLiquid()) return null;
                    if (new Canvas(w, ground, r, x + i, 1, z + k, 0, 0, 0).surface(x + i, z + k) < y + 28) return null;
                }
        return build(w, ground, r, x, y, z, s.kind, element(b));
    }

    private static Canvas build(World w, Canvas.Ground ground, Random r, int x, int y, int z, Kind kind, Element e) {
        return switch (kind) {
            case DEN -> DragonDen.draw(w, ground, r, x, y, z, e);
            case ROOST -> DragonRoost.draw(w, ground, r, x, y, z, e);
            case HYDRA_CAVE -> HydraCave.draw(w, ground, r, x, y, z);
            case MAUSOLEUM -> Ruins.mausoleum(w, ground, r, x, y, z);
            case GRAVEYARD -> Ruins.graveyard(w, ground, r, x, y, z);
        };
    }

    /**
     * Builds one here and now. Its chunks must be loaded.
     *
     * @param y the first free block over the ground, or the middle of a den
     */
    public static boolean place(World w, Random r, Kind kind, Element e, int x, int y, int z) {
        int reach = kind.reach;
        if (w.isRemote || !w.checkChunksExist(x - reach, 0, z - reach, x + reach, 0, z + reach)) return false;
        Canvas c = build(w, Canvas.live(w), r, x, y, z, kind, e);
        if (c != null) c.stamp();
        return c != null;
    }
}
