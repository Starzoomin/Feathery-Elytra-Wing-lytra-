package dev.winglytra.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Tells the "Match Frost Themes" wing colours which Frost Themes theme is on, by reading Frost Themes' own config file
 * (config/frost-themes.json, field "theme"; zoom-themes.json from before the rename is used only when the new file
 * doesn't exist yet). No code dependency on Frost Themes: if it isn't installed, or is set to
 * Off, this returns null and the wings fall back to soft silver. The file is re-read at most once a second, and only
 * when it changed, so switching themes re-colours the wings within a second.
 */
public final class FrostThemeLink {
    private FrostThemeLink() {}

    private static long checkedAt, fileTime = -1;
    private static String theme;

    public static String theme() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 1000) return theme;
        checkedAt = now;
        Path dir = FabricLoader.getInstance().getConfigDir();
        Path p = dir.resolve("frost-themes.json");
        if (!Files.exists(p)) p = dir.resolve("zoom-themes.json");
        try {
            if (!Files.exists(p)) { theme = null; fileTime = -1; return null; }
            long t = Files.getLastModifiedTime(p).toMillis();
            if (t == fileTime) return theme;
            fileTime = t;
            try (Reader r = Files.newBufferedReader(p)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                JsonElement e = o.get("theme");
                theme = e == null || e.isJsonNull() ? null : e.getAsString();
            }
        } catch (Exception e) {
            theme = null;                            // half-written file: try again next second
            fileTime = -1;
        }
        return theme;
    }
}
