package industries.angelic.mobrewindiceandfire.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import industries.angelic.mobrewindiceandfire.CommonProxy;
import industries.angelic.mobrewindiceandfire.MyrmexNet;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Hive;
import industries.angelic.mobrewindiceandfire.entity.MyrmexHives.Room;

/** The staff's list of a colony's rooms, or its choice of a new one. */
public final class MyrmexStaffScreen extends GuiScreen {

    private static final int WIDE = 248, HIGH = 166, PAGE = 5;
    private static final String[] KINDS = { "food", "nursery", "misc", "enterance_surface", "enterance_bottom" };
    private static final int[] ORDER = { MyrmexHives.FOOD, MyrmexHives.NURSERY, MyrmexHives.SURFACE, MyrmexHives.BOTTOM,
        MyrmexHives.MISC };

    private final Hive hive;
    private final int score, color;
    private final int[] at;
    private final List<Room> rooms = new ArrayList<>();
    private int page;

    private MyrmexStaffScreen(NBTTagCompound n) {
        hive = new MyrmexHives("client").copy(n.getCompoundTag("Hive"));
        score = n.getInteger("Score");
        at = n.hasKey("At") ? n.getIntArray("At") : null;
        color = hive.jungle ? 0x35EA15 : 0xFFBF00;
    }

    public static void receive(NBTTagCompound n) {
        Minecraft mc = Minecraft.getMinecraft();
        if (n.hasKey("Hive")) {
            mc.displayGuiScreen(new MyrmexStaffScreen(n));
            return;
        }
        int[] numbers = n.getIntArray("Args");
        Object[] args = new Object[numbers.length];
        for (int i = 0; i < args.length; i++) args[i] = numbers[i];
        String line = n.getString("Line");
        mc.ingameGUI
            .func_110326_a((line.endsWith("lowered") ? EnumChatFormatting.RED : "") + I18n.format(line, args), false);
    }

    private static String text(String key, Object... args) {
        return I18n.format("message." + CommonProxy.ID + ".myrmex." + key, args);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        buttonList.clear();
        int i = (width - WIDE) / 2, j = (height - HIGH) / 2;
        if (at != null) {
            for (int n = 0; n < ORDER.length; n++) buttonList.add(
                new GuiButton(
                    10 + ORDER[n],
                    i + 50,
                    j + 35 + n * 25,
                    150,
                    20,
                    text("establishroom_" + KINDS[ORDER[n]])));
            return;
        }
        rooms.clear();
        for (int kind = 0; kind < KINDS.length; kind++)
            for (Room room : hive.rooms()) if (room.kind == kind) rooms.add(room);
        page = MathHelper.clamp_int(page, 0, Math.max(0, (rooms.size() - 1) / PAGE));
        buttonList.add(
            new GuiButton(0, i + 124, j + 15, 120, 20, text(hive.reproduces() ? "disablebreeding" : "enablebreeding")));
        GuiButton back = new GuiButton(1, i + 5, j + 150, 20, 14, "<"),
            next = new GuiButton(2, i + 223, j + 150, 20, 14, ">");
        back.visible = page > 0;
        next.visible = (page + 1) * PAGE < rooms.size();
        buttonList.add(back);
        buttonList.add(next);
        for (int n = page * PAGE; n < Math.min(rooms.size(), (page + 1) * PAGE); n++)
            buttonList.add(new GuiButton(100 + n, i + 193, j + 37 + n % PAGE * 22, 50, 20, text("delete")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("ID", hive.id);
        if (at != null) {
            n.setString("Do", "add");
            n.setInteger("Kind", button.id - 10);
            n.setIntArray("At", at);
            int side = MathHelper.floor_double(mc.thePlayer.rotationYaw / 90 + .5) & 3;
            n.setInteger("Dir", new int[] { 1, 2, 0, 3 }[side]);
            MyrmexNet.ask(n);
            mc.displayGuiScreen(null);
            return;
        }
        if (button.id == 0) {
            hive.toggle();
            n.setString("Do", "breed");
            n.setBoolean("On", hive.reproduces());
            MyrmexNet.ask(n);
        } else if (button.id == 1) page--;
        else if (button.id == 2) page++;
        else if (button.id >= 100 && button.id - 100 < rooms.size()) {
            Room room = rooms.get(button.id - 100);
            hive.remove(room.x, room.y, room.z);
            n.setString("Do", "delete");
            n.setIntArray("At", new int[] { room.x, room.y, room.z });
            MyrmexNet.ask(n);
        }
        initGui();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partial) {
        drawDefaultBackground();
        int i = (width - WIDE) / 2, j = (height - HIGH) / 2;
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(
                new ResourceLocation(
                    CommonProxy.ID,
                    "textures/gui/myrmex_staff_" + (hive.jungle ? "jungle" : "desert") + ".png"));
        drawTexturedModalRect(i, j, 0, 0, WIDE, HIGH);
        String title = hive.name()
            .isEmpty() ? text("colony") : text("colony_named", hive.name());
        fontRendererObj
            .drawStringWithShadow(title, width / 2 - fontRendererObj.getStringWidth(title) / 2, j + 5, color);
        if (at != null) {
            String line = text("create_new_room", at[0], at[1], at[2]);
            fontRendererObj
                .drawStringWithShadow(line, width / 2 - fontRendererObj.getStringWidth(line) / 2, j + 16, color);
        } else {
            fontRendererObj.drawStringWithShadow(text("hive_opinion", score), i + 10, j + 20, color);
            fontRendererObj.drawStringWithShadow(text("rooms"), i + 10, j + 33, color);
            for (int n = page * PAGE; n < Math.min(rooms.size(), (page + 1) * PAGE); n++) {
                Room room = rooms.get(n);
                fontRendererObj.drawStringWithShadow(
                    text("room." + KINDS[room.kind], room.x, room.y, room.z),
                    i + 10,
                    j + 44 + n % PAGE * 22,
                    color);
            }
        }
        super.drawScreen(mouseX, mouseY, partial);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
