package industries.angelic.mobrewindiceandfire.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Content;
import industries.angelic.mobrewindiceandfire.entity.EntityGhost;

public final class GraveyardSoil extends Block {

    public GraveyardSoil() {
        super(Material.ground);
        setHardness(5);
        setResistance(1);
        setStepSound(soundTypeGravel);
        setBlockName(CommonProxy.ID + ".graveyard_soil");
        setBlockTextureName(CommonProxy.ID + ":graveyard_soil");
        setCreativeTab(CreativeTabs.tabBlock);
        setTickRandomly(true);
    }

    public static void register() {
        GraveyardSoil soil = new GraveyardSoil();
        GameRegistry.registerBlock(soil, "graveyard_soil");
        MinecraftForge.EVENT_BUS.register(soil);
        if (Content.allowBlock(Content.ghosts, soil) && Content.recipes) GameRegistry.addRecipe(
            new ItemStack(soil),
            " E ",
            "EDE",
            " E ",
            'D',
            new ItemStack(Blocks.dirt, 1, 1),
            'E',
            CommonProxy.ectoplasm);
    }

    @Override
    public void updateTick(World w, int x, int y, int z, Random random) {
        if (!Content.ghosts || w.isRemote
            || w.isDaytime()
            || w.difficultySetting == EnumDifficulty.PEACEFUL
            || random.nextInt(9) != 0
            || !w.isAirBlock(x, y + 1, z)
            || !w.checkChunksExist(x - 3, y, z - 3, x + 3, y + 2, z + 3)) return;
        if (w
            .getEntitiesWithinAABB(
                EntityGhost.class,
                AxisAlignedBB.getBoundingBox(x - 32, y - 32, z - 32, x + 33, y + 33, z + 33))
            .size() >= 10) return;
        EntityGhost ghost = new EntityGhost(w);
        ghost.setLocationAndAngles(x + .5, y + .5, z + .5, random.nextFloat() * 360, 0);
        ghost.onSpawnWithEgg(null);
        ghost.setHomeArea(x, y, z, 16);
        w.spawnEntityInWorld(ghost);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void haunt(LivingDeathEvent event) {
        if (!Content.ghosts || !Config.deathGhosts
            || !(event.entityLiving instanceof EntityPlayer player)
            || player.worldObj.isRemote
            || player.worldObj.difficultySetting == EnumDifficulty.PEACEFUL
            || !(player.getAITarget() instanceof EntityPlayer attacker)
            || attacker == player
            || player.getRNG()
                .nextInt(3) != 0)
            return;
        if (event.source != DamageSource.fall && event.source != DamageSource.lava
            && event.source != DamageSource.drown
            && !player.isPotionActive(Potion.poison)) return;
        EntityGhost ghost = new EntityGhost(player.worldObj);
        ghost.copyLocationAndAnglesFrom(player);
        ghost.onSpawnWithEgg(null);
        player.worldObj.spawnEntityInWorld(ghost);
    }
}
