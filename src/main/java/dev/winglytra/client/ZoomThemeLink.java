package dev.winglytra.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Tells the "Match Zoom theme" wing colours which Zoom Themes theme is on, by reading Zoom Themes' own config file
 * (config/zoom-themes.json, field "theme"). No code dependency on Zoom Themes: if it isn't installed, or is set to
 * Off, this returns null and the wings fall back to soft silver. The file is re-read at most once a second, and only
 * when it changed, so switching themes re-colours the wings within a second.
 */
public final class ZoomThemeLink {
    private ZoomThemeLink() {}

    private static long checkedAt, fileTime = -1;
    private static String theme;

    public static String theme() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 1000) return theme;
        checkedAt = now;
        Path p = FabricLoader.getInstance().getConfigDir().resolve("zoom-themes.json");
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
