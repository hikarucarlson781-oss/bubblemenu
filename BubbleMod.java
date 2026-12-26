package bubble;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import java.util.regex.*;

public class BubbleMod implements ClientModInitializer {
    public static Config cfg;
    public static KeyMapping openKey;
    static final String[] THEMES = {"Blue", "Purple", "Pink", "Cyan", "Rainbow"};
    static final String[] FILTERS = {"None", "Warm", "Cool", "Sunset", "Dim"};
    private static final int[] TINTS = {0, 0x18FF9A30, 0x183080FF, 0x20FF4A70, 0x38000000};
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static int accent() {
        if (cfg.theme == 4) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.65f, 1f);
        int[] colors = {0xFF4D8DFF, 0xFFA66BFF, 0xFFFF6BC1, 0xFF3FE0F0};
        return colors[Math.floorMod(cfg.theme, 4)];
    }

    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            g.fill(x + in, y + i, x + w - in, y + i + 1, color);
            g.fill(x + in, y + h - i - 1, x + w - in, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    @Override
    public void onInitializeClient() {
        cfg = Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("bubblemenu", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("Open Bubble Menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openKey.consumeClick()) if (mc.screen == null) mc.setScreen(new BubbleScreen());
        });
        // Only reads incoming messages. The mod never sends anything to the server.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && cfg.autoTrack) track(message.getString().replaceAll("§.", "").trim());
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bubblemenu", "hud"), (g, delta) -> hud(g));
    }

    private static void track(String text) {
        try {
            Matcher sale = Pattern.compile(cfg.saleRegex).matcher(text);
            Matcher paid = Pattern.compile(cfg.paidRegex).matcher(text);
            if (sale.find()) add(true, parse(sale.group(1)), "Auto sale");
            else if (paid.find()) add(false, parse(paid.group(2)), "From " + paid.group(1));
        } catch (RuntimeException ignored) { }
    }

    static double parse(String s) {
        s = s.replace(",", "").toUpperCase();
        double mult = s.endsWith("K") ? 1e3 : s.endsWith("M") ? 1e6 : s.endsWith("B") ? 1e9 : 1;
        if (mult > 1) s = s.substring(0, s.length() - 1);
        return Double.parseDouble(s) * mult;
    }

    static String money(double v) {
        if (v >= 1e9) return String.format("$%.2fB", v / 1e9);
        if (v >= 1e6) return String.format("$%.2fM", v / 1e6);
        if (v >= 1e3) return String.format("$%.2fK", v / 1e3);
        return String.format("$%.2f", v);
    }

    static void add(boolean sale, double amount, String note) {
        cfg.transactions.add(new Config.Tx(sale, amount, note));
        cfg.save();
    }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (TINTS[Math.floorMod(cfg.filter, TINTS.length)] != 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), TINTS[Math.floorMod(cfg.filter, TINTS.length)]);
        if (cfg.fpsHud) g.drawString(mc.font, mc.getFps() + " FPS", 6, 6, accent(), true);
        if (!cfg.armorHud) return;
        int y = cfg.hudY;
        if (cfg.glow) round(g, cfg.hudX - 2, y - 2, 74, 84, 7, accent() & 0x70FFFFFF);
        round(g, cfg.hudX, y, 70, 80, 6, 0xB0101020);
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                g.renderItem(stack, cfg.hudX + 4, y + 2);
                int max = stack.getMaxDamage();
                int pct = max > 0 ? (max - stack.getDamageValue()) * 100 / max : 100;
                int color = pct > 50 ? 0xFF6BFF8A : pct > 20 ? 0xFFFFD24D : 0xFFFF5555;
                g.drawString(mc.font, pct + "%" + (pct <= 20 ? " !" : ""), cfg.hudX + 25, y + 6, color, true);
            } else {
                g.drawString(mc.font, "--", cfg.hudX + 25, y + 6, 0xFF777788, true);
            }
            y += 19;
        }
    }
}
