package industries.angelic.mobrewindiceandfire;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import industries.angelic.mobrewindiceandfire.client.EquipmentModel;
import industries.angelic.mobrewindiceandfire.entity.EntityIafDragon.Element;
import industries.angelic.mobrewindiceandfire.entity.EntitySeaSerpent;
import industries.angelic.mobrewindiceandfire.entity.EntityTroll;

public final class CreatureArmor extends ItemArmor {

    private static final String[] PIECES = { "helmet", "chestplate", "leggings", "boots" };
    private static final String[][] PATTERNS = { { "###", "# #" }, { "# #", "###", "###" }, { "###", "# #", "# #" },
        { "# #", "# #" } };
    private static final int[] RESISTANCE = { 10, 30, 20, 10 };

    public enum Kind {
        DRAGON,
        TIDE,
        TROLL,
        CHITIN
    }

    private final Kind kind;
    private final Item ingredient;
    private final Element element;
    private final String texture;

    static void register() {
        ArmorMaterial dragon = EnumHelper.addArmorMaterial("MRIAF_DRAGONSCALE", 36, new int[] { 3, 8, 6, 3 }, 15);
        ArmorMaterial tide = EnumHelper.addArmorMaterial("MRIAF_TIDE", 30, new int[] { 3, 7, 6, 3 }, 25);
        for (Element e : Element.values()) for (int i = 0; i < e.colors.length; i++)
            set(dragon, "armor_" + e.colors[i], DragonItems.scales[4 * e.ordinal() + i], Kind.DRAGON, e);
        for (int i = 0; i < EntitySeaSerpent.COLORS.length; i++)
            set(tide, "tide_" + EntitySeaSerpent.COLORS[i], CommonProxy.serpentScales[i], Kind.TIDE, null);
        ArmorMaterial troll = EnumHelper.addArmorMaterial("MRIAF_TROLL", 20, new int[] { 3, 7, 5, 2 }, 10);
        for (int i = 0; i < EntityTroll.TYPES.length; i++)
            set(troll, EntityTroll.TYPES[i] + "_troll_leather", CommonProxy.trollLeather[i], Kind.TROLL, null);
        ArmorMaterial chitin = EnumHelper.addArmorMaterial("MRIAF_CHITIN", 20, new int[] { 4, 8, 5, 3 }, 15);
        for (int i = 0; i < 2; i++)
            set(chitin, "myrmex_" + (i == 1 ? "jungle" : "desert"), MyrmexItems.chitin[i], Kind.CHITIN, null);
        MinecraftForge.EVENT_BUS.register(new ProjectileProtection());
    }

    private static void set(ArmorMaterial material, String name, Item ingredient, Kind kind, Element element) {
        boolean active = Content.equipment && switch (kind) {
            case DRAGON -> Content.dragon(element);
            case TIDE -> Content.serpents;
            case TROLL -> Content.trolls;
            case CHITIN -> Content.myrmex;
        };
        for (int i = 0; i < 4; i++) {
            Item piece = CommonProxy.item(
                name + "_" + PIECES[i],
                new CreatureArmor(active ? material : Inactive.MATERIAL, i, name, ingredient, kind, element));
            piece.setMaxDamage(material.getDurability(i));
            piece.setCreativeTab(net.minecraft.creativetab.CreativeTabs.tabCombat);
            if (!Content.allow(active, piece) || !Content.recipes) continue;
            if (kind == Kind.TROLL && i == 0)
                GameRegistry.addRecipe(new ItemStack(piece), "###", "U U", '#', ingredient, 'U', CommonProxy.trollTusk);
            else GameRegistry.addRecipe(new ItemStack(piece), PATTERNS[i], '#', ingredient);
        }
    }

    // ItemArmor copies protection from its material at construction, including for already worn armor.
    private static final class Inactive {

        static final ArmorMaterial MATERIAL = EnumHelper.addArmorMaterial("MRIAF_INACTIVE", 1, new int[4], 0);
    }

    private CreatureArmor(ArmorMaterial material, int slot, String name, Item ingredient, Kind kind, Element element) {
        super(material, 0, slot);
        this.ingredient = ingredient;
        this.kind = kind;
        this.element = element;
        if (kind == Kind.CHITIN) {
            texture = CommonProxy.ID + ":textures/models/armor/" + name + "_layer_" + (slot == 2 ? 2 : 1) + ".png";
            return;
        }
        String layer = switch (kind) {
            case DRAGON -> name;
            case TIDE -> "armor_" + name;
            default -> "armor_troll_" + name.substring(0, name.indexOf('_'));
        };
        texture = CommonProxy.ID + ":textures/models/armor/" + layer + (slot == 2 ? "_legs" : "") + ".png";
    }

    @Override
    public boolean getIsRepairable(ItemStack stack, ItemStack other) {
        return other.getItem() == ingredient;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type) {
        return texture;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, int slot) {
        return kind == Kind.CHITIN ? null : EquipmentModel.hide(kind, element, armorType, wearer);
    }

    @SideOnly(Side.CLIENT)
    static void describeResistance(int slot, List<String> lines) {
        lines.add(I18n.format("message." + CommonProxy.ID + ".breathResist", RESISTANCE[slot]));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer p, List<String> lines, boolean advanced) {
        if (kind == Kind.DRAGON) describeResistance(armorType, lines);
        else if (kind == Kind.TROLL)
            lines.add(I18n.format("message." + CommonProxy.ID + ".projectileResist", RESISTANCE[armorType]));
        else if (kind == Kind.TIDE) lines.add(I18n.format("message." + CommonProxy.ID + ".tide"));
    }

    public static float breathDamage(EntityLivingBase victim, float amount) {
        return reduce(victim, amount, Kind.DRAGON);
    }

    public static final class ProjectileProtection {

        @SubscribeEvent
        public void protect(LivingHurtEvent event) {
            if (event.source.isProjectile()) event.ammount = reduce(event.entityLiving, event.ammount, Kind.TROLL);
        }
    }

    private static float reduce(EntityLivingBase victim, float amount, Kind kind) {
        int percent = 100;
        for (int slot = 0; slot < 4; slot++) {
            ItemStack piece = victim.getEquipmentInSlot(4 - slot);
            if (piece == null || !Content.available(piece)) continue;
            Item item = piece.getItem();
            if ((kind == Kind.DRAGON && item instanceof Dragonsteel.Plate)
                || item instanceof CreatureArmor armor && armor.kind == kind) percent -= RESISTANCE[slot];
        }
        return percent == 100 ? amount : amount * percent / 100F;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (!Content.available(stack) || kind != Kind.TIDE || world.isRemote || player.ticksExisted % 10 != 0) return;
        int count = 0;
        for (ItemStack piece : player.inventory.armorInventory) {
            if (piece == null || !(piece.getItem() instanceof CreatureArmor other) || other.kind != Kind.TIDE) continue;
            // Refresh once per player, even when wearing several colors.
            if (count == 0 && piece != stack) return;
            count++;
        }
        if (count == 0) return;
        player.addPotionEffect(new PotionEffect(Potion.waterBreathing.id, 50, 0, true));
        if (player.isWet()) player.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 50, count - 1, true));
    }
}
