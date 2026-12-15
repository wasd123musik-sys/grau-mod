package de.flugmod;

import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Speichert das Flug-Tempo in config/flugmod.properties. */
public final class Einstellungen {
    public static final float MIN = 0.5f;
    public static final float MAX = 10f;

    public static float tempo = 1f;

    private Einstellungen() {
    }

    private static Path datei() {
        return FabricLoader.getInstance().getConfigDir().resolve("flugmod.properties");
    }

    public static void laden() {
        try {
            Path d = datei();
            if (Files.exists(d)) {
                Properties p = new Properties();
                try (Reader r = Files.newBufferedReader(d)) {
                    p.load(r);
                }
                tempo = Math.max(MIN, Math.min(MAX, Float.parseFloat(p.getProperty("tempo", "1"))));
            }
        } catch (Exception e) {
            tempo = 1f;
        }
    }

    public static void speichern() {
        try {
            Properties p = new Properties();
            p.setProperty("tempo", Float.toString(tempo));
            try (Writer w = Files.newBufferedWriter(datei())) {
                p.store(w, "Flug-Mod");
            }
        } catch (Exception ignored) {
        }
    }
}
