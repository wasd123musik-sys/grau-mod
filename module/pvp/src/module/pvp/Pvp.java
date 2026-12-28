package module.pvp;

import com.mojang.blaze3d.platform.NativeImage;
import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Schalter;
import net.minecraft.SharedConstants;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Einfache Texturen und sparsame Grafik-Einstellungen. Alles wird beim Ausschalten zurueckgestellt. */
public final class Pvp implements Modul {
    /** Diesen Namen kennt auch das Natur-Pack, es macht dann Pause. */
    private static final String ORDNER = "PvP-Pack";
    private static final String ID = "file/" + ORDNER;
    private static final String NATUR = "file/Natur-Pack";
    private static final int FASSUNG = 1;

    private Kontext k;
    private Schalter sparen;
    private Schalter extrem;
    private boolean gespart;
    private int groesse;

    @Override
    public void start(Kontext k) throws IOException {
        this.k = k;
        sparen = k.schalter("sparen", "Grafik-Einstellungen für FPS", true);
        extrem = k.schalter("extrem", "Noch einfachere Texturen", false);
        gespart = "ja".equals(k.wert("gespart"));
        k.jedenTick(mc -> {
            if (mc.gui.screen() != null || mc.gui.overlay() != null) {
                return;
            }
            if (sparen.an() != gespart) {
                einstellungen(mc, sparen.an());
            }
            if ((extrem.an() ? 4 : 8) != groesse) {
                try {
                    anwenden(mc);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        });
        anwenden(k.mc());
    }

    private void anwenden(Minecraft mc) throws IOException {
        groesse = extrem.an() ? 4 : 8;
        Path ziel = mc.getResourcePackDirectory().resolve(ORDNER);
        Path marke = ziel.resolve("fertig-" + FASSUNG + "-" + groesse + "-" + SharedConstants.getCurrentVersion().name() + ".txt");
        boolean neu = !Files.exists(marke);
        if (neu) {
            Files.createDirectories(ziel);
            try (var alte = Files.newDirectoryStream(ziel, "fertig-*.txt")) {
                for (Path p : alte) {
                    Files.delete(p);
                }
            }
            int format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).major();
            Files.writeString(ziel.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"PvP-Pack (Lade-Mod)\",\"min_format\":"
                    + format + ",\"max_format\":" + format + "}}");
            vereinfachen(mc, ziel, auspacken(ziel));
            Files.write(marke, "ok".getBytes(StandardCharsets.UTF_8));
        }
        PackRepository r = mc.getResourcePackRepository();
        boolean warAn = r.getSelectedIds().contains(ID);
        if (warAn && !neu && !r.getSelectedIds().contains(NATUR)) {
            return;
        }
        r.reload();
        if (!r.isAvailable(ID)) {
            throw new IOException("Minecraft erkennt das Pack nicht");
        }
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        boolean mitNatur = liste.remove(NATUR);
        liste.remove(ID);
        liste.add(ID);
        r.setSelected(liste);
        mc.options.updateResourcePacks(r);
        if (warAn && !mitNatur) {
            mc.reloadResourcePacks();
        }
    }

    private static Set<String> auspacken(Path ziel) throws IOException {
        Set<String> namen = new HashSet<>();
        try (ZipInputStream zip = new ZipInputStream(Pvp.class.getResourceAsStream("/pack.zip"))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                Path d = ziel.resolve(e.getName());
                Files.createDirectories(d.getParent());
                Files.write(d, zip.readAllBytes());
                namen.add(e.getName().substring("assets/minecraft/".length()));
            }
        }
        return namen;
    }

    /** Rechnet die Block-Texturen des eigenen Spiels klein; bewegte Texturen bleiben stehen. */
    private void vereinfachen(Minecraft mc, Path ziel, Set<String> eigene) throws IOException {
        Map<Identifier, IoSupplier<InputStream>> alle = new TreeMap<>();
        mc.getVanillaPackResources().fullResources()
                .listResources(PackType.CLIENT_RESOURCES, "minecraft", "textures/block", alle::put);
        for (Map.Entry<Identifier, IoSupplier<InputStream>> e : alle.entrySet()) {
            String pfad = e.getKey().getPath();
            if (!pfad.endsWith(".png") || eigene.contains(pfad)) {
                continue;
            }
            String name = pfad.substring(pfad.lastIndexOf('/') + 1, pfad.length() - 4);
            try (InputStream in = e.getValue().get(); NativeImage b = NativeImage.read(in)) {
                int w = b.getWidth();
                int h = Math.min(b.getHeight(), w); // nur das erste Bild
                int[] q = new int[w * h];
                boolean voll = true;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        q[y * w + x] = b.getPixel(x, y);
                        voll &= q[y * w + x] >>> 24 == 255;
                    }
                }
                boolean laub = name.endsWith("_leaves");
                boolean kurz = name.equals("short_grass") || name.equals("fern") || name.equals("tall_grass_top")
                        || name.equals("large_fern_top") || name.equals("short_dry_grass") || name.equals("tall_dry_grass");
                if (kurz) {
                    q = halbHoch(q, w, h);
                }
                // Erze, Redstone, Tueren und Durchsichtiges bleiben erkennbar
                boolean klein = (voll || laub) && w == h && w >= 16 && !name.contains("ore") && !name.contains("redstone")
                        && !name.contains("door") && !name.contains("furnace") && !name.contains("tnt") && !name.contains("table")
                        && !name.startsWith("destroy") && !name.contains("command") && !name.contains("observer");
                int g = klein ? groesse : w;
                int gh = klein ? groesse : h;
                try (NativeImage neu = new NativeImage(g, gh, false)) {
                    for (int y = 0; y < gh; y++) {
                        for (int x = 0; x < g; x++) {
                            neu.setPixel(x, y, klein ? mittel(q, w, x * w / g, y * h / gh, w / g, laub) : q[y * w + x]);
                        }
                    }
                    Path d = ziel.resolve("assets/minecraft/" + pfad);
                    Files.createDirectories(d.getParent());
                    neu.writeToFile(d);
                }
            }
        }
    }

    private static int[] halbHoch(int[] q, int w, int h) {
        int[] z = new int[q.length];
        for (int y = h / 2; y < h; y++) {
            System.arraycopy(q, Math.min(h - 1, (y - h / 2) * 2 + 1) * w, z, y * w, w);
        }
        return z;
    }

    private static int mittel(int[] q, int w, int x0, int y0, int n, boolean laub) {
        long r = 0;
        long g = 0;
        long b = 0;
        int k = 0;
        for (int y = y0; y < y0 + n; y++) {
            for (int x = x0; x < x0 + n; x++) {
                int p = q[y * w + x];
                if (p >>> 24 > 100) {
                    r += p >> 16 & 255;
                    g += p >> 8 & 255;
                    b += p & 255;
                    k++;
                }
            }
        }
        if (k == 0) {
            return laub ? 0xFF505050 : 0;
        }
        return 0xFF000000 | (int) (r / k) << 16 | (int) (g / k) << 8 | (int) (b / k);
    }

    // ------------------------------------------------------------------ Grafik-Einstellungen

    private void einstellungen(Minecraft mc, boolean an) {
        Options o = mc.options;
        stellen(an, "wolken", o.cloudStatus(), CloudStatus.OFF, CloudStatus::valueOf, Enum::name);
        stellen(an, "partikel", o.particles(), ParticleStatus.MINIMAL, ParticleStatus::valueOf, Enum::name);
        stellen(an, "laub", o.cutoutLeaves(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "schatten", o.entityShadows(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "licht", o.ambientOcclusion(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "rand", o.vignette(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "transparenz", o.improvedTransparency(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "wackeln", o.bobView(), false, Boolean::valueOf, String::valueOf);
        stellen(an, "farben", o.biomeBlendRadius(), 0, Integer::valueOf, String::valueOf);
        gespart = an;
        k.merken("gespart", an ? "ja" : "nein");
        o.save();
    }

    /** An: alten Wert merken und sparsamen setzen. Aus: alten Wert zurueckholen. */
    private <T> void stellen(boolean an, String name, OptionInstance<T> option, T sparsam, Function<String, T> lesen,
                             Function<T, String> schreiben) {
        if (an) {
            k.merken("vorher." + name, schreiben.apply(option.get()));
            option.set(sparsam);
        } else {
            String alt = k.wert("vorher." + name);
            if (alt != null) {
                option.set(lesen.apply(alt));
            }
        }
    }

    @Override
    public void stopp(Kontext k) {
        Minecraft mc = k.mc();
        if (!mc.isRunning()) {
            return;
        }
        if (gespart) {
            einstellungen(mc, false);
        }
        PackRepository r = mc.getResourcePackRepository();
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        if (liste.remove(ID)) {
            r.setSelected(liste);
            mc.options.updateResourcePacks(r);
        }
    }
}
