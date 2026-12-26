package bubble;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public static class Tx {
        public boolean sale; public double amount; public String note;
        public Tx(boolean sale, double amount, String note) { this.sale = sale; this.amount = amount; this.note = note; }
    }
    public static class Profile { public int filter; public boolean shaders; }

    public int theme = 0, filter = 0, opacity = 80, scale = 100;
    public int x = 40, y = 30, w = 390, h = 240, hudX = 8, hudY = 60;
    public boolean animations = true, armorHud = true, fpsHud = true, glow = true, autoTrack = true;
    // Best-guess message formats. Edit them in config/bubblemenu.json to match your server.
    // Keep the ^ and $ so another player's chat message cannot fake a payment.
    public String saleRegex = "^You sold .+ for \\$([0-9][0-9.,]*[KMBkmb]?)[.!]?$";
    public String paidRegex = "^(\\w{3,16}) paid you \\$([0-9][0-9.,]*[KMBkmb]?)[.!]?$";
    public List<Tx> transactions = new ArrayList<>();
    public Profile[] profiles = new Profile[3];

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("bubblemenu.json"); }

    public static Config load() {
        try {
            if (Files.exists(path())) {
                Config c = GSON.fromJson(Files.readString(path()), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            // Keep a copy so a typo in the file does not wipe the history.
            try { Files.copy(path(), path().resolveSibling("bubblemenu.broken.json"), StandardCopyOption.REPLACE_EXISTING); }
            catch (Exception ignored) { }
        }
        return new Config();
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); }
        catch (Exception e) { System.err.println("Bubble Menu could not save: " + e); }
    }
}
