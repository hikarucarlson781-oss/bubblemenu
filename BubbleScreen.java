package bubble;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static bubble.BubbleMod.*;

public class BubbleScreen extends Screen {
    private static final String[] TABS = {"Dashboard", "Money Tracker", "Shaders", "Armor", "Visuals", "HUD", "Settings"};
    private static int tab = 0;
    private record Hit(int x, int y, int w, int h, Runnable action) { }
    private final List<Hit> hits = new ArrayList<>();
    private String amount = "", status = "";
    private float anim = 0;
    private long last = System.currentTimeMillis();
    private boolean closing;
    private int drag; // 1 move menu, 2 resize, 3 move HUD
    private double grabX, grabY;
    private GuiGraphics g;
    private int mx, my;

    public BubbleScreen() { super(Component.literal("Bubble Menu")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { }
    @Override public void onClose() { closing = true; }
    @Override public void tick() { if (closing && (anim <= 0 || !cfg.animations)) minecraft.setScreen(null); }
    @Override public void removed() { cfg.save(); }

    private float scale() {
        return Math.min(cfg.scale / 100f, Math.min(width / (float) cfg.w, height / (float) cfg.h));
    }
    private double lx(double screenX) { return (screenX - cfg.x) / scale(); }
    private double ly(double screenY) { return (screenY - cfg.y) / scale(); }

    private void text(String s, int x, int y, int color) { g.drawString(font, s, x, y, color, true); }

    private void button(String label, int x, int y, int w, Runnable action) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 16;
        round(g, x, y, w, 16, 8, hover ? accent() : 0x50FFFFFF);
        g.drawCenteredString(font, label, x + w / 2, y + 4, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, 16, action));
    }

    private void card(String label, String value, int x, int y, int w) {
        round(g, x, y, w, 40, 10, 0x35FFFFFF);
        text(label, x + 7, y + 5, 0xFFB8B8D0);
        g.pose().pushMatrix();
        g.pose().translate(x + 7, y + 18);
        g.pose().scale(1.7f, 1.7f);
        text(value, 0, 0, accent());
        g.pose().popMatrix();
    }

    @Override
    public void render(GuiGraphics graphics, int screenX, int screenY, float delta) {
        g = graphics;
        hits.clear();
        long now = System.currentTimeMillis();
        float step = (now - last) / 180f;
        last = now;
        anim = cfg.animations ? Math.max(0, Math.min(1, anim + (closing ? -step : step))) : 1;
        cfg.x = Math.max(0, Math.min(cfg.x, Math.max(0, width - (int) (cfg.w * scale()))));
        cfg.y = Math.max(0, Math.min(cfg.y, Math.max(0, height - (int) (cfg.h * scale()))));
        mx = (int) lx(screenX);
        my = (int) ly(screenY);

        float pop = scale() * (0.85f + 0.15f * anim);
        g.pose().pushMatrix();
        g.pose().translate(cfg.x + cfg.w * (scale() - pop) / 2, cfg.y + cfg.h * (scale() - pop) / 2);
        g.pose().scale(pop, pop);
        int alpha = (int) (cfg.opacity * 2.55f * anim) << 24;
        round(g, 3, 5, cfg.w, cfg.h, 18, (int) (90 * anim) << 24);
        round(g, -2, -2, cfg.w + 4, cfg.h + 4, 20, (accent() & 0xFFFFFF) | ((int) (150 * anim) << 24));
        round(g, 0, 0, cfg.w, cfg.h, 18, alpha | 0x0E0E1C);
        g.fillGradient(10, 22, cfg.w - 10, 23, accent(), 0x00FFFFFF);

        double sales = 0, paid = 0;
        int count = 0;
        for (Config.Tx t : cfg.transactions) {
            if (t.sale) { sales += t.amount; count++; } else paid += t.amount;
        }
        text("● Bubble Menu", 14, 9, accent());
        text("Tracked: " + money(sales + paid), cfg.w - 140, 9, 0xFFFFFFFF);
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            if (i == tab) round(g, 6, 29 + i * 20, 88, 18, 9, accent() & 0x80FFFFFF);
            button(TABS[i], 8, 30 + i * 20, 84, () -> tab = n);
        }

        int x = 104, y = 30, w = cfg.w - x - 10, half = (w - 6) / 2;
        if (tab == 0) {
            card("From selling items", money(sales), x, y, half);
            card("Paid to you", money(paid), x + half + 6, y, half);
            card("Total sales", "" + count, x, y + 46, half);
            card("Transactions", "" + cfg.transactions.size(), x + half + 6, y + 46, half);
            card("Average sale", money(count == 0 ? 0 : sales / count), x, y + 92, w);
            text("Recent", x, y + 138, 0xFFB8B8D0);
            int row = y + 150;
            for (int i = cfg.transactions.size() - 1; i >= 0 && row < cfg.h - 12; i--, row += 11) {
                Config.Tx t = cfg.transactions.get(i);
                text((t.sale ? "Sale  " : "Paid  ") + money(t.amount) + "  " + t.note, x, row, 0xFFFFFFFF);
            }
        } else if (tab == 1) {
            text("Type an amount (e.g. 2.5M):", x, y, 0xFFB8B8D0);
            round(g, x, y + 12, w, 20, 8, 0x40000000);
            text("$" + amount + "_", x + 8, y + 18, 0xFFFFFFFF);
            button("Add sale", x, y + 40, half, () -> addEntry(true));
            button("Add payment", x + half + 6, y + 40, half, () -> addEntry(false));
            button("Auto-track chat: " + onOff(cfg.autoTrack), x, y + 62, w, () -> cfg.autoTrack = !cfg.autoTrack);
            button("Undo last entry", x, y + 84, w, () -> {
                if (!cfg.transactions.isEmpty()) cfg.transactions.remove(cfg.transactions.size() - 1);
                cfg.save();
            });
            text(status, x, y + 108, accent());
        } else if (tab == 2) {
            boolean iris = FabricLoader.getInstance().isModLoaded("iris");
            text(iris ? "Iris found. Shaders: " + irisState() : "Iris is not installed.", x, y, 0xFFFFFFFF);
            text("Water, sky, shadows and bloom come from your shader pack.", x, y + 12, 0xFFB8B8D0);
            if (iris) {
                button("Toggle shaders", x, y + 28, half, () -> setShaders(!shadersOn()));
                button("Pick shader pack", x + half + 6, y + 28, half, this::openIris);
            }
            button("FPS preset", x, y + 50, half, () -> preset(8, false));
            button("Pretty preset", x + half + 6, y + 50, half, () -> preset(16, true));
            for (int i = 0; i < 3; i++) {
                int n = i;
                button("Save profile " + (i + 1), x, y + 76 + i * 20, half, () -> {
                    Config.Profile p = new Config.Profile();
                    p.filter = cfg.filter;
                    p.shaders = shadersOn();
                    cfg.profiles[n] = p;
                    cfg.save();
                    status = "Saved profile " + (n + 1);
                });
                button("Load profile " + (i + 1), x + half + 6, y + 76 + i * 20, half, () -> {
                    Config.Profile p = cfg.profiles[n];
                    if (p == null) { status = "That profile is empty"; return; }
                    cfg.filter = p.filter;
                    setShaders(p.shaders);
                });
            }
            text(status, x, y + 140, accent());
        } else if (tab == 3) {
            button("Armor HUD: " + onOff(cfg.armorHud), x, y, w, () -> cfg.armorHud = !cfg.armorHud);
            button("HUD glow: " + onOff(cfg.glow), x, y + 22, w, () -> cfg.glow = !cfg.glow);
            text("Glow uses your theme color (try Rainbow).", x, y + 46, 0xFFB8B8D0);
        } else if (tab == 4) {
            button("Theme: " + THEMES[Math.floorMod(cfg.theme, 5)], x, y, w, () -> cfg.theme = (cfg.theme + 1) % 5);
            button("Color filter: " + FILTERS[Math.floorMod(cfg.filter, 5)], x, y + 22, w, () -> cfg.filter = (cfg.filter + 1) % 5);
        } else if (tab == 5) {
            button("FPS display: " + onOff(cfg.fpsHud), x, y, w, () -> cfg.fpsHud = !cfg.fpsHud);
            text("Drag the armor HUD with the mouse to move it.", x, y + 24, 0xFFB8B8D0);
            button("Reset HUD position", x, y + 38, w, () -> { cfg.hudX = 8; cfg.hudY = 60; });
        } else {
            button("Scale - (" + cfg.scale + "%)", x, y, half, () -> cfg.scale = Math.max(60, cfg.scale - 10));
            button("Scale +", x + half + 6, y, half, () -> cfg.scale = Math.min(150, cfg.scale + 10));
            button("Opacity - (" + cfg.opacity + "%)", x, y + 22, half, () -> cfg.opacity = Math.max(30, cfg.opacity - 10));
            button("Opacity +", x + half + 6, y + 22, half, () -> cfg.opacity = Math.min(100, cfg.opacity + 10));
            button("Animations: " + onOff(cfg.animations), x, y + 44, w, () -> cfg.animations = !cfg.animations);
            button("Save", x, y + 66, half, () -> cfg.save());
            button("Load", x + half + 6, y + 66, half, () -> cfg = Config.load());
            button("Reset to defaults (keeps history)", x, y + 88, w, () -> {
                Config fresh = new Config();
                fresh.transactions = cfg.transactions;
                cfg = fresh;
                cfg.save();
            });
            text("Change the key in Options > Controls.", x, y + 112, 0xFFB8B8D0);
        }
        text("◢", cfg.w - 14, cfg.h - 13, accent());
        g.pose().popMatrix();
    }

    private static String onOff(boolean b) { return b ? "On" : "Off"; }

    private void addEntry(boolean sale) {
        try {
            double v = parse(amount);
            if (v <= 0) throw new NumberFormatException();
            add(sale, v, "Manual");
            amount = "";
            status = "Added " + money(v);
        } catch (NumberFormatException e) {
            status = "Enter a valid amount first";
        }
    }

    private void preset(int distance, boolean shadows) {
        minecraft.options.renderDistance().set(distance);
        minecraft.options.entityShadows().set(shadows);
        minecraft.options.save();
        status = "Preset applied";
    }

    // Iris is optional, so it is reached through its public API by reflection.
    private Object iris(String method, Class<?> type, Object arg) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            if (method.equals("openMainIrisScreenObj")) return api.getMethod(method, Object.class).invoke(instance, arg);
            Object config = api.getMethod("getConfig").invoke(instance);
            Class<?> configApi = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            if (type == null) return configApi.getMethod(method).invoke(config);
            return configApi.getMethod(method, type).invoke(config, arg);
        } catch (Exception e) {
            status = "Iris is not available";
            return null;
        }
    }
    private boolean shadersOn() {
        return FabricLoader.getInstance().isModLoaded("iris") && Boolean.TRUE.equals(iris("areShadersEnabled", null, null));
    }
    private void setShaders(boolean on) {
        if (FabricLoader.getInstance().isModLoaded("iris")) iris("setShadersEnabledAndApply", boolean.class, on);
    }
    private String irisState() { return shadersOn() ? "enabled (needs a pack selected)" : "off"; }
    private void openIris() {
        if (iris("openMainIrisScreenObj", null, this) instanceof Screen screen) minecraft.setScreen(screen);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (e.button() != 0 || closing) return false;
        double x = lx(e.x()), y = ly(e.y());
        for (Hit h : hits) {
            if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) {
                h.action.run();
                cfg.save();
                return true;
            }
        }
        if (x >= cfg.w - 18 && x <= cfg.w && y >= cfg.h - 18 && y <= cfg.h) drag = 2;
        else if (x >= 0 && x <= cfg.w && y >= 0 && y <= 24) { drag = 1; grabX = e.x() - cfg.x; grabY = e.y() - cfg.y; }
        else if (cfg.armorHud && e.x() >= cfg.hudX && e.x() <= cfg.hudX + 70 && e.y() >= cfg.hudY && e.y() <= cfg.hudY + 80) {
            drag = 3; grabX = e.x() - cfg.hudX; grabY = e.y() - cfg.hudY;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drag == 1) { cfg.x = (int) (e.x() - grabX); cfg.y = (int) (e.y() - grabY); }
        if (drag == 2) {
            cfg.w = Math.max(340, Math.min(600, (int) lx(e.x())));
            cfg.h = Math.max(220, Math.min(400, (int) ly(e.y())));
        }
        if (drag == 3) { cfg.hudX = (int) (e.x() - grabX); cfg.hudY = (int) (e.y() - grabY); }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        drag = 0;
        cfg.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (openKey.matches(e)) { onClose(); return true; }
        if (tab == 1) {
            int k = e.key();
            char c = 0;
            if (k >= GLFW.GLFW_KEY_0 && k <= GLFW.GLFW_KEY_9) c = (char) k;
            if (k >= GLFW.GLFW_KEY_KP_0 && k <= GLFW.GLFW_KEY_KP_9) c = (char) ('0' + k - GLFW.GLFW_KEY_KP_0);
            if (k == GLFW.GLFW_KEY_PERIOD || k == GLFW.GLFW_KEY_KP_DECIMAL) c = '.';
            if (k == GLFW.GLFW_KEY_K || k == GLFW.GLFW_KEY_M || k == GLFW.GLFW_KEY_B) c = (char) k;
            if (c != 0 && amount.length() < 12) { amount += c; return true; }
            if (k == GLFW.GLFW_KEY_BACKSPACE && !amount.isEmpty()) {
                amount = amount.substring(0, amount.length() - 1);
                return true;
            }
        }
        return super.keyPressed(e);
    }
}
