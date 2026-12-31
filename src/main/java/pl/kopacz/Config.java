package pl.kopacz;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public Set<String> blocks = new TreeSet<>();
    public String wand = "";
    public boolean allBlocks = false, onlyArea = true, autoTool = true, saveTool = true,
            onlyVisible = true, rotate = true, topDown = true, stopFull = true,
            stopHurt = true, noUnderFeet = true, avoidLava = true;
    public boolean autoWalk = true;
    public int delay = 2;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("kopacz.json");
    public static Config INSTANCE = load();

    private static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            return c != null ? c : new Config();
        } catch (Exception e) {
            return new Config();
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(INSTANCE));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
