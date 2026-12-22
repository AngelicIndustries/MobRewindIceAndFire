package industries.angelic.mobrewindiceandfire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.TrollWeapon;

public final class TrollWeaponRenderer implements IItemRenderer {

    private final CitadelRig model = new CitadelRig("TrollWeapon", 11);

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return type != ItemRenderType.FIRST_PERSON_MAP;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        if (type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON)
            return helper == ItemRendererHelper.EQUIPPED_BLOCK;
        return type == ItemRenderType.ENTITY
            && (helper == ItemRendererHelper.ENTITY_ROTATION || helper == ItemRendererHelper.ENTITY_BOBBING);
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1, 1, 1, 1);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(MonsterRenderer.weapon(((TrollWeapon) item.getItem()).weapon));
            if (type == ItemRenderType.INVENTORY) {
                GL11.glTranslatef(6, 11, 0);
                GL11.glRotatef(37, 0, 0, 1);
                GL11.glRotatef(75, 0, 1, 0);
                GL11.glScalef(6, 6, 6);
            } else {
                if (type == ItemRenderType.ENTITY) GL11.glScalef(.45F, .45F, .45F);
                else GL11.glTranslatef(.5F, .5F, .5F);
                if (type == ItemRenderType.EQUIPPED) {
                    GL11.glRotatef(-45, 0, 1, 0);
                    GL11.glRotatef(65, 1, 0, 0);
                    GL11.glTranslatef(0, .62F, 0);
                    GL11.glScalef(1.25F, 1.25F, 1.25F);
                } else if (type == ItemRenderType.EQUIPPED_FIRST_PERSON) {
                    GL11.glRotatef(-45, 0, 1, 0);
                    GL11.glRotatef(-18, 1, 0, 0);
                    GL11.glScalef(.67F, .67F, .67F);
                }
                GL11.glRotatef(180, 1, 0, 0);
                GL11.glRotatef(75, 0, 1, 0);
            }
            model.part("log1")
                .render(.0625F);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
