package dev.winglytra.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.winglytra.WingLytra;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * "Skin with wings": a skin PNG from config/wing-lytra/skins/ that replaces your skin while the wings are out.
 * Files are watched: save over the PNG (or drop in a new one) and the game picks it up within a second,
 * no restart and no rebuild needed.
 */
public final class SkinSwap {
    private SkinSwap() {}

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("winglytra", "dynamic/wing_skin");

    private static String loadedName;
    private static long loadedStamp = Long.MIN_VALUE;
    private static boolean loadedOk;
    private static long nextCheck;
    /** Last problem with the chosen file, shown in the settings screen; null when fine. */
    public static volatile String error;

    public static Path folder() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("wing-lytra").resolve("skins");
        try { Files.createDirectories(p); } catch (Exception ignored) {}
        return p;
    }

    /** The PNG files in the skins folder, sorted by name. */
    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(folder())) {
            s.filter(Files::isRegularFile)
             .map(f -> f.getFileName().toString())
             .filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".png"))
             .sorted(String.CASE_INSENSITIVE_ORDER)
             .forEach(out::add);
        } catch (Exception ignored) {}
        return out;
    }

    /**
     * The texture for the chosen skin file, (re)loading it when the file changed. Call on the render thread.
     * Returns null when no file is chosen or it can't be used (see {@link #error}).
     */
    public static Identifier texture(String name) {
        if (name == null || name.isBlank()) return null;
        long now = System.currentTimeMillis();
        if (name.equals(loadedName) && now < nextCheck) return loadedOk ? TEXTURE : null;
        nextCheck = now + 1000;

        Path file = folder().resolve(name);
        long stamp;
        try {
            stamp = Files.getLastModifiedTime(file).toMillis() ^ Files.size(file);
        } catch (Exception e) {
            error = "Skin file \"" + name + "\" not found";
            loadedName = name; loadedOk = false; loadedStamp = Long.MIN_VALUE;
            return null;
        }
        if (name.equals(loadedName) && stamp == loadedStamp) return loadedOk ? TEXTURE : null;

        loadedName = name;
        loadedStamp = stamp;
        loadedOk = load(file);
        return loadedOk ? TEXTURE : null;
    }

    private static boolean load(Path file) {
        NativeImage img;
        try (InputStream in = Files.newInputStream(file)) {
            img = NativeImage.read(in);
        } catch (Exception e) {
            error = "Couldn't read " + file.getFileName() + " (is it a PNG?)";
            WingLytra.LOG.warn("Wing-Lytra: could not read skin {}", file, e);
            return false;
        }
        int w = img.getWidth(), h = img.getHeight();
        if (w != h || w < 64 || w % 64 != 0) {
            img.close();
            error = file.getFileName() + " is " + w + "x" + h + ", skins must be 64x64";
            return false;
        }
        // Same as vanilla skins: the base layer is always solid, only the outer (hat/jacket) layer can be see-through.
        int k = w / 64;
        solid(img, 0, 0, 32, 16, k);
        solid(img, 0, 16, 64, 32, k);
        solid(img, 16, 48, 48, 64, k);

        Minecraft mc = Minecraft.getInstance();
        mc.getTextureManager().release(TEXTURE);
        mc.getTextureManager().register(TEXTURE, new DynamicTexture(() -> "Wing-Lytra skin", img));
        error = null;
        WingLytra.LOG.info("Wing-Lytra: loaded wing skin {}", file.getFileName());
        return true;
    }

    private static void solid(NativeImage img, int x0, int y0, int x1, int y1, int k) {
        for (int y = y0 * k; y < y1 * k; y++)
            for (int x = x0 * k; x < x1 * k; x++)
                img.setPixel(x, y, img.getPixel(x, y) | 0xFF000000);
    }

    /** Opens the skins folder in the system file browser. */
    public static void openFolder() {
        Path p = folder().toAbsolutePath();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[]{"explorer", p.toString()}
                : os.contains("mac") ? new String[]{"open", p.toString()}
                : new String[]{"xdg-open", p.toString()};
        try {
            new ProcessBuilder(cmd).start();
        } catch (Exception e) {
            WingLytra.LOG.warn("Wing-Lytra: could not open {}", p, e);
        }
    }
}
