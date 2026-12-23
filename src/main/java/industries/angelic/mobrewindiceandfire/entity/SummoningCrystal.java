package industries.angelic.mobrewindiceandfire.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;
import industries.angelic.mobrewindiceandfire.Habitat;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;

public final class SummoningCrystal extends Item {

    private static final String KEY = CommonProxy.ID + "_bound_dragons";
    private static final String BOND = "DragonBond";
    private final Element element;
    @SideOnly(Side.CLIENT)
    private IIcon active;

    public SummoningCrystal(Element e) {
        this.element = e;
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister icons) {
        String name = CommonProxy.ID + ":summon_crystal_" + element.name;
        itemIcon = icons.registerIcon(name);
        active = icons.registerIcon(name + "_active");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconIndex(ItemStack stack) {
        return getIcon(stack, 0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int pass) {
        return stack.hasTagCompound() && stack.getTagCompound()
            .hasKey(BOND) ? active : itemIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer p, java.util.List<String> lines, boolean advanced) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(BOND)) return;
        if (!tag.getString("DragonName")
            .isEmpty()) lines.add(tag.getString("DragonName"));
        lines.add(
            net.minecraft.client.resources.I18n
                .format("message." + CommonProxy.ID + ".crystal.dimension", tag.getInteger("DragonDimension")));
    }

    boolean bind(EntityIafDragon d, EntityPlayer p, ItemStack stack) {
        if (element != d.element || !d.owns(p) || !d.isEntityAlive()) return false;
        if (d.worldObj.isRemote) return true;
        NBTTagCompound n = stack.getTagCompound();
        if (n == null) stack.setTagCompound(n = new NBTTagCompound());
        // A crystal whose dragon died or left the dimension can be bound again.
        if (n.hasKey(BOND) && (n.getInteger("DragonDimension") != d.dimension
            || index(d.worldObj).entries.containsKey(n.getString(BOND)))) return true;
        forget(d);
        d.bond = UUID.randomUUID()
            .toString();
        n.setString(BOND, d.bond);
        n.setInteger("DragonDimension", d.dimension);
        if (d.hasCustomNameTag()) n.setString("DragonName", d.getCustomNameTag());
        track(d);
        p.inventory.markDirty();
        p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".bound"));
        return true;
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer p, World w, int x, int y, int z, int face, float dx,
        float dy, float dz) {
        NBTTagCompound n = stack.getTagCompound();
        if (n == null || !n.hasKey(BOND) || face != 1 || !p.canPlayerEdit(x, y + 1, z, face, stack)) return false;
        if (w.isRemote) return true;
        String bond = n.getString(BOND);
        EntityIafDragon d = n.getInteger("DragonDimension") == w.provider.dimensionId ? find(w, bond, p) : null;
        if (d == null || d.element != element || d.ridingEntity != null || d.riddenByEntity != null || d.getLeashed()) {
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".summon.failed"));
            return true;
        }
        double a = x + .5, b = y + 1, c = z + .5;
        AxisAlignedBB box = d.boundingBox.getOffsetBoundingBox(a - d.posX, b - d.posY, c - d.posZ);
        if (box.minY < 0 || box.maxY > Habitat.ceiling(w)
            || !w.getCollidingBoundingBoxes(d, box)
                .isEmpty()
            || !w.checkNoEntityCollision(box, d)) {
            p.addChatMessage(new ChatComponentTranslation("message." + CommonProxy.ID + ".horn.space"));
            return true;
        }
        forget(d);
        d.bond = "";
        d.recall(a, b, c, p.rotationYaw);
        w.updateEntityWithOptionalForce(d, false);
        n.removeTag(BOND);
        n.removeTag("DragonDimension");
        n.removeTag("DragonName");
        p.inventory.markDirty();
        d.playSound("mob.endermen.portal", 1, 1);
        return true;
    }

    private static EntityIafDragon find(World w, String bond, EntityPlayer owner) {
        Locations index = index(w);
        Location pos = index.entries.get(bond);
        if (pos == null || !pos.owner.equals(
            owner.getUniqueID()
                .toString()))
            return null;
        // Only read a chunk previously recorded by this server. Never take coordinates from the item.
        if (Config.crystalLoadChunk && w instanceof WorldServer server
            && !server.theChunkProviderServer.chunkExists(pos.x, pos.z))
            server.theChunkProviderServer.loadChunk(pos.x, pos.z);
        for (Object o : w.loadedEntityList)
            if (o instanceof EntityIafDragon d && d.isEntityAlive() && bond.equals(d.bond) && d.owns(owner)) return d;
        return null;
    }

    static void track(EntityIafDragon d) {
        if (d.bond.isEmpty() || d.worldObj.isRemote) return;
        Locations index = index(d.worldObj);
        int x = MathHelper.floor_double(d.posX) >> 4, z = MathHelper.floor_double(d.posZ) >> 4;
        Location prev = index.entries.get(d.bond);
        if (prev == null || prev.x != x || prev.z != z || !prev.owner.equals(d.func_152113_b())) {
            index.entries.put(d.bond, new Location(d.func_152113_b(), x, z));
            index.markDirty();
        }
    }

    static void forget(EntityIafDragon d) {
        if (d.bond == null || d.bond.isEmpty() || d.worldObj.isRemote) return;
        Locations index = index(d.worldObj);
        if (index.entries.remove(d.bond) != null) index.markDirty();
    }

    private static Locations index(World w) {
        Locations data = (Locations) w.perWorldStorage.loadData(Locations.class, KEY);
        if (data == null) {
            data = new Locations(KEY);
            w.perWorldStorage.setData(KEY, data);
        }
        return data;
    }

    private static final class Location {

        final String owner;
        final int x, z;

        Location(String owner, int x, int z) {
            this.owner = owner;
            this.x = x;
            this.z = z;
        }
    }

    public static final class Locations extends WorldSavedData {

        private final Map<String, Location> entries = new HashMap<>();

        public Locations(String name) {
            super(name);
        }

        @Override
        public void writeToNBT(NBTTagCompound n) {
            NBTTagList list = new NBTTagList();
            for (Map.Entry<String, Location> entry : entries.entrySet()) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setString(BOND, entry.getKey());
                Location loc = entry.getValue();
                tag.setString("Owner", loc.owner);
                tag.setInteger("X", loc.x);
                tag.setInteger("Z", loc.z);
                list.appendTag(tag);
            }
            n.setTag("Locations", list);
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            entries.clear();
            NBTTagList list = n.getTagList("Locations", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                entries.put(
                    tag.getString(BOND),
                    new Location(tag.getString("Owner"), tag.getInteger("X"), tag.getInteger("Z")));
            }
        }
    }
}
