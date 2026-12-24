package industries.angelic.mobrewindiceandfire.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.GuiOpenEvent;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.Config;

/** The title screen as an open book on a table, its pages turning. */
public final class DragonMenu extends GuiMainMenu {

    private static final int DRAWINGS = 22;
    private static final ResourceLocation TITLE = new ResourceLocation("textures/gui/title/minecraft.png");
    private final Random random = new Random();
    private final String splash;
    private int[][] pictures;
    private int ticks, page;
    private boolean turning;
    private float shown;

    /** Puts it in place of vanilla's screen, and only of that: another mod's menu stays. */
    public static final class Opener {

        @SubscribeEvent
        public void open(GuiOpenEvent event) {
            if (Config.mainMenu && event.gui != null
                && event.gui.getClass() == GuiMainMenu.class
                && DepEnsurerAPI.isPresent(CommonProxy.ID, "dragons")) event.gui = new DragonMenu();
        }
    }

    private DragonMenu() {
        splash = splash();
        draw();
    }

    private String splash() {
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                Minecraft.getMinecraft()
                    .getResourceManager()
                    .getResource(new ResourceLocation(CommonProxy.ID, "splashes.txt"))
                    .getInputStream(),
                StandardCharsets.UTF_8))) {
            List<String> lines = reader.lines()
                .filter(
                    line -> !line.trim()
                        .isEmpty())
                .collect(Collectors.toList());
            return lines.isEmpty() ? "" : lines.get(random.nextInt(lines.size()));
        } catch (IOException e) {
            return "";
        }
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(CommonProxy.ID, "textures/gui/main_menu/" + name + ".png");
    }

    private void draw() {
        shown = 0;
        pictures = new int[1 + random.nextInt(2)][];
        boolean left = random.nextBoolean();
        for (int i = 0; i < pictures.length; i++) {
            left = !left;
            pictures[i] = new int[] { 1 + random.nextInt(DRAWINGS),
                left ? -143 - random.nextInt(20) : 30 + random.nextInt(20), random.nextInt(25) };
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        int beat = ticks % 40;
        if (shown < 1 && !turning && beat < 30) shown += .1F;
        if (shown > 0 && beat > 30) shown -= .1F;
        if (beat == 0) turning = true;
        if (turning && ticks % 2 == 0 && ++page == 6) {
            page = 0;
            turning = false;
            draw();
        }
        ticks++;
    }

    private void sheet(ResourceLocation texture, int x, int y, int w, int h) {
        mc.getTextureManager()
            .bindTexture(texture);
        func_146110_a(x, y, 0, 0, w, h, w, h);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partial) {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1, 1, 1, 1);
        sheet(texture("table"), 0, 0, width, height);
        sheet(texture("bestiary_menu"), 50, 0, width - 100, height);
        if (turning) sheet(texture("page_" + (page + 1)), 50, 0, width - 100, height);
        else {
            float wide = width / 427F, high = height / 427F;
            int size = (int) (Math.min(wide, high) * 192);
            GL11.glColor4f(1, 1, 1, MathHelper.clamp_float(shown, 0, 1));
            for (int[] p : pictures) sheet(
                texture("drawing_" + p[0]),
                (int) (p[1] * wide) + width / 2,
                (int) (p[2] * high) + height / 5,
                size,
                size);
            GL11.glColor4f(1, 1, 1, 1);
        }
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        mc.getTextureManager()
            .bindTexture(TITLE);
        int x = width / 2 - 137;
        drawTexturedModalRect(x, 30, 0, 0, 155, 44);
        drawTexturedModalRect(x + 155, 30, 0, 45, 155, 44);
        ForgeHooksClient.renderMainMenu(this, fontRendererObj, width, height);
        if (!splash.isEmpty()) {
            GL11.glPushMatrix();
            GL11.glTranslatef(width / 2 + 90, 70, 0);
            GL11.glRotatef(-20, 0, 0, 1);
            float size = 1.8F
                - MathHelper.abs(MathHelper.sin(Minecraft.getSystemTime() % 1000L / 1000F * (float) Math.PI * 2) * .1F);
            size = size * 100 / (fontRendererObj.getStringWidth(splash) + 32);
            GL11.glScalef(size, size, size);
            drawCenteredString(fontRendererObj, splash, 0, -8, 0xffffff00);
            GL11.glPopMatrix();
        }
        List<String> brandings = FMLCommonHandler.instance()
            .getBrandings(true);
        for (int i = 0; i < brandings.size(); i++) drawString(
            fontRendererObj,
            brandings.get(brandings.size() - 1 - i),
            2,
            height - 10 - i * (fontRendererObj.FONT_HEIGHT + 1),
            -1);
        String rights = "Copyright Mojang AB. Do not distribute!";
        drawString(fontRendererObj, rights, width - fontRendererObj.getStringWidth(rights) - 2, height - 10, -1);
        for (Object button : buttonList) ((GuiButton) button).drawButton(mc, mouseX, mouseY);
    }
}
