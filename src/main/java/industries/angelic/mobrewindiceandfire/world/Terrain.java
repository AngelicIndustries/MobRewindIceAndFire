package industries.angelic.mobrewindiceandfire.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraftforge.oredict.OreDictionary;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

/** The blocks one element leaves behind, and what it turns natural terrain into. */
final class Terrain {

    final Block stone, cobble, gravel, dirt, grass, path, wood, heap, pile;
    private final Block[] ores;

    Terrain(Element element) {
        String name = switch (element) {
            case FIRE -> "charred";
            case ICE -> "frozen";
            case LIGHTNING -> "crackled";
        };
        stone = find(Blocks.stone, name + "_stone");
        cobble = find(stone, name + "_cobblestone");
        gravel = find(Blocks.gravel, name + "_gravel");
        dirt = find(Blocks.dirt, name + "_dirt");
        grass = find(Blocks.grass, name + "_grass");
        path = find(dirt, name + "_dirt_path");
        wood = find(cobble, element == Element.ICE ? "frozen_splinters" : "ash");
        heap = find(cobble, element == Element.ICE ? "dragon_ice" : "ash");
        pile = find(null, switch (element) {
            case FIRE -> "gold_pile";
            case ICE -> "silver_pile";
            case LIGHTNING -> "copper_pile";
        });
        Block amethyst = Block.getBlockFromName("etfuturum:budding_amethyst");
        ores = switch (element) {
            case FIRE -> new Block[] { Blocks.emerald_ore };
            case ICE -> new Block[] { find(ore("oreSapphire", Blocks.lapis_ore), "sapphire_ore") };
            case LIGHTNING -> new Block[] { amethyst == null ? Blocks.quartz_ore : amethyst };
        };
    }

    /** A block of this mod, if it exists and its switch is on. */
    static Block find(Block fallback, String name) {
        Block b = Block.getBlockFromName(CommonProxy.ID + ":" + name);
        if (b == null && name.startsWith("charred_"))
            b = Block.getBlockFromName(CommonProxy.ID + ":" + name.replace("charred_", "chared_"));
        return b != null && Content.active(b) ? b : fallback;
    }

    private static Block ore(String name, Block fallback) {
        for (net.minecraft.item.ItemStack stack : OreDictionary.getOres(name)) {
            Block b = Block.getBlockFromItem(stack.getItem());
            int meta = stack.getItemDamage();
            if (b != Blocks.air && b != null && (meta == 0 || meta == OreDictionary.WILDCARD_VALUE)) return b;
        }
        return fallback;
    }

    Block lining(Random r, int ratio) {
        if (r.nextInt(ratio + 1) != 0) return r.nextBoolean() ? stone : cobble;
        if (r.nextBoolean()) return ores[r.nextInt(ores.length)];
        double chance = r.nextDouble();
        if (chance <= .15) return r.nextBoolean() ? Blocks.diamond_ore : Blocks.emerald_ore;
        if (chance <= .45) return switch (r.nextInt(4)) {
            case 0 -> Blocks.lapis_ore;
            case 1 -> Blocks.redstone_ore;
            case 2 -> Blocks.gold_ore;
            default -> find(ore("oreSilver", Blocks.gold_ore), "silver_ore");
        };
        return switch (r.nextInt(3)) {
            case 0 -> Blocks.coal_ore;
            case 1 -> Blocks.iron_ore;
            default -> find(ore("oreCopper", Blocks.iron_ore), "copper_ore");
        };
    }

    /** @return what the element makes of a block, or null for nothing */
    Block transform(Block b) {
        if (Habitat.turf(b)) return grass;
        if (b == Blocks.gravel) return gravel;
        if (Habitat.soil(b) || b == Blocks.mycelium) return dirt;
        if (Habitat.rock(b)) return stone;
        if (b == Blocks.cobblestone || b == Blocks.mossy_cobblestone) return cobble;
        String name = Block.blockRegistry.getNameForObject(b);
        return "etfuturum:grass_path".equals(name) ? path : burn(b);
    }

    /** What is left of a tree or plant. */
    Block burn(Block b) {
        Material m = b.getMaterial();
        if (b instanceof net.minecraft.block.BlockLog || b == Blocks.planks) return wood;
        return m == Material.leaves || b instanceof BlockBush || m == Material.vine ? Blocks.air : null;
    }

    /** Whether treasure may lie on it. */
    boolean floor(Block b) {
        return b == stone || b == cobble || Habitat.rock(b);
    }
}
