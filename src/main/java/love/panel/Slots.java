package love.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Два слота координат. Файл: config/lyubimayapanel.properties, отдельно для каждого мира и сервера. */
final class Slots {
    static final String HOME = "home";
    static final String SPOT = "spot";

    record Pos(String dimension, double x, double y, double z, float yaw, float pitch) {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("lyubimayapanel.properties");
    }

    private static String key(String slot) {
        Minecraft mc = Minecraft.getInstance();
        String world = "unknown";
        if (mc.getSingleplayerServer() != null) {
            world = "world:" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                    .toAbsolutePath().normalize().getFileName();
        } else if (mc.getCurrentServer() != null) {
            world = "server:" + mc.getCurrentServer().ip;
        }
        return world + "|" + slot;
    }

    private static Properties read() throws IOException {
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                p.load(r);
            }
        }
        return p;
    }

    static Pos load(String slot) throws IOException {
        String v = read().getProperty(key(slot));
        if (v == null) return null;
        String[] s = v.split(";");
        try {
            return new Pos(s[0], Double.parseDouble(s[1]), Double.parseDouble(s[2]), Double.parseDouble(s[3]),
                    Float.parseFloat(s[4]), Float.parseFloat(s[5]));
        } catch (RuntimeException e) {
            throw new IOException("Повреждён файл координат", e);
        }
    }

    /** Пишет сначала во временный файл, чтобы не потерять данные при сбое. */
    static void save(String slot, Pos pos) throws IOException {
        Properties p = read();
        p.setProperty(key(slot), pos.dimension() + ";" + pos.x() + ";" + pos.y() + ";" + pos.z()
                + ";" + pos.yaw() + ";" + pos.pitch());
        Files.createDirectories(file().getParent());
        Path tmp = file().resolveSibling("lyubimayapanel.tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            p.store(w, "LyubimayaPanel");
        }
        Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
    }
}
