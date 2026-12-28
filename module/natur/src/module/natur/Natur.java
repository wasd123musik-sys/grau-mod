package module.natur;

import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Regler;
import de.lademod.api.Schalter;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Legt das mitgelieferte Resource Pack in den Ordner "resourcepacks" und schaltet es an bzw. wieder aus. */
public final class Natur implements Modul {
    private static final String ORDNER = "Natur-Pack";
    /** Erhoehen, wenn sich der Maler aendert. */
    private static final int REST_FASSUNG = 5;
    private static final String ID = "file/" + ORDNER;

    private Schalter busch;
    private boolean buschGeladen;
    private Schalter gras;
    private boolean grasGeladen;
    private Schalter laubAn;
    private Regler laubZahl;
    private Schalter weich;
    private Schalter restAn;
    private volatile boolean maltGerade;
    private Boolean restFertig;
    private boolean beendet;
    private boolean pause;
    private Throwable fehler;
    private boolean gescheitert;
    private Regler weite;
    private Schalter automatisch;
    private final Laub laub = new Laub();
    private final Naehe naehe = new Naehe();

    @Override
    public void start(Kontext k) throws IOException {
        weite = k.regler("weite", "Detail-Weite (Blöcke)", 16, 128, 16, 48);
        automatisch = k.schalter("auto", "Bei Rucklern automatisch weniger Details", true);
        busch = k.schalter("busch", "Fluffige Blätter", true);
        gras = k.schalter("gras", "3D-Gras", true);
        weich = k.schalter("weich", "Weiche Übergänge", true);
        Uebergang.anmelden();
        restAn = k.schalter("rest", "Alle übrigen Blöcke schärfer", true);
        laubAn = k.schalter("laub", "Loses Laub am Boden", true);
        laubZahl = k.regler("laubzahl", "Lose Blätter", 50, 800, 50, 150);
        k.jedenTick(mc -> {
            // Erst umstellen, wenn das Menue zu ist, damit nicht bei jedem Klick alles neu laedt
            if (fehler != null) {
                throw new IllegalStateException("Nachmalen ging nicht", fehler);
            }
            if (pvp(mc)) {
                pause = true;
                laub.tick(mc, false, 0);
                return;
            }
            if (pause) {
                if (mc.gui.overlay() != null) {
                    return;
                }
                pause = false;
                try {
                    anwenden(mc);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                return;
            }
            naehe.tick(mc, (int) weite.wert(), automatisch.an());
            laub.tick(mc, laubAn.an(), (int) laubZahl.wert());
            if ((busch.an() != buschGeladen || weich.an() != Uebergang.an || gras.an() != grasGeladen) && mc.gui.screen() == null && mc.gui.overlay() == null) {
                try {
                    anwenden(mc);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        });
        if (pvp(k.mc())) {
            pause = true;
        } else {
            anwenden(k.mc());
        }
        k.jedenTick(mc -> restPruefen(k, mc));
    }

    /** Malt die uebrigen Bloecke einmal im Hintergrund, danach liegen sie fertig im Pack-Ordner. */
    private void restPruefen(Kontext k, Minecraft mc) {
        if (pause) {
            return;
        }
        Path ziel = mc.getResourcePackDirectory().resolve(ORDNER);
        Path marke = ziel.resolve("rest-" + REST_FASSUNG + ".txt");
        if (restFertig == null) {
            restFertig = Files.exists(marke);
        }
        if (!restAn.an() && restFertig && mc.gui.screen() == null && mc.gui.overlay() == null) {
            try {
                for (String s : Files.readAllLines(marke)) {
                    Path datei = ziel.resolve("assets/minecraft/" + s);
                    Files.deleteIfExists(datei);
                    Files.deleteIfExists(datei.resolveSibling(datei.getFileName() + ".mcmeta"));
                }
                Files.delete(marke);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            restFertig = false;
            mc.reloadResourcePacks();
        }
        if (maltGerade || gescheitert || restFertig || !restAn.an() || mc.gui.overlay() != null) {
            return;
        }
        maltGerade = true;
        k.meldung("§7Alle Blöcke werden nachgemalt ...");
        Thread t = new Thread(() -> {
            try {
                List<String> fertig = Rest.malen(mc, ziel, vonHand());
                int n = fertig.size();
                Files.write(marke, fertig);
                mc.execute(() -> {
                    maltGerade = false;
                    restFertig = true;
                    if (!beendet) {
                        mc.reloadResourcePacks();
                        k.meldung("§a" + n + " Texturen nachgemalt");
                    }
                });
            } catch (Throwable e) {
                mc.execute(() -> {
                    maltGerade = false;
                    gescheitert = true;
                    if (!beendet) {
                        fehler = e;
                    }
                });
            }
        }, "Natur-Pack Maler");
        t.setDaemon(true);
        t.start();
    }

    private static Set<String> vonHand() throws IOException {
        Set<String> s = new HashSet<>();
        try (ZipInputStream zip = new ZipInputStream(Natur.class.getResourceAsStream("/pack.zip"))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                s.add(e.getName().substring("assets/minecraft/".length()));
            }
        }
        return s;
    }

    /** Ist gerade das PvP-Pack an? Dann ruht das Natur-Pack ganz. */
    private static boolean pvp(Minecraft mc) {
        return mc.getResourcePackRepository().getSelectedIds().contains("file/PvP-Pack");
    }

    private void anwenden(Minecraft mc) throws IOException {
        buschGeladen = busch.an();
        grasGeladen = gras.an();
        // Muss vor dem Neuladen feststehen, weil es beim Laden der Modelle eingebaut wird
        boolean weichNeu = weich.an() != Uebergang.an || buschGeladen != Uebergang.laub || grasGeladen != Uebergang.gras;
        Uebergang.an = weich.an();
        Uebergang.laub = buschGeladen;
        Uebergang.gras = grasGeladen;
        boolean neu = auspacken(mc.getResourcePackDirectory().resolve(ORDNER));
        PackRepository r = mc.getResourcePackRepository();
        boolean warAn = r.getSelectedIds().contains(ID);
        if (warAn && !neu && !weichNeu) {
            return; // normaler Spielstart, alles schon da
        }
        r.reload();
        if (!r.isAvailable(ID)) {
            throw new IOException("Minecraft erkennt das Pack nicht");
        }
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        liste.remove(ID);
        liste.add(ID); // ganz oben
        r.setSelected(liste);
        mc.options.updateResourcePacks(r); // laedt neu, wenn sich die Auswahl geaendert hat
        if (warAn) {
            mc.reloadResourcePacks();
        }
    }

    /** true, wenn sich eine Datei geaendert hat. */
    private static boolean auspacken(Path ziel) throws IOException {
        int format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).major();
        String meta = "{\"pack\":{\"description\":\"Natur-Pack (Lade-Mod)\",\"min_format\":" + format
                + ",\"max_format\":" + format + "}}";
        boolean neu = schreiben(ziel.resolve("pack.mcmeta"), meta.getBytes(StandardCharsets.UTF_8));
        neu |= zip("/pack.zip", ziel, true);
        // Die alten Kreuz-Modelle (bis 6.0) wieder entfernen, das Laub baut jetzt Uebergang
        neu |= zip("/busch.zip", ziel, false);
        // Die Geraeusche (8.3 und 8.4) gehoeren jetzt der Sound-Mod
        Path klang = ziel.resolve("assets/minecraft/sounds.json");
        if (Files.exists(klang)) {
            Files.delete(klang);
            for (String o : new String[]{"natur", "step"}) {
                Path ordner = ziel.resolve("assets/minecraft/sounds/" + o);
                if (Files.isDirectory(ordner)) {
                    try (var dateien = Files.newDirectoryStream(ordner, "*.ogg")) {
                        for (Path d : dateien) {
                            Files.delete(d);
                        }
                    }
                }
            }
            neu = true;
        }
        neu |= zip("/gras.zip", ziel, false);
        return neu;
    }

    /** Schreibt die Dateien aus dem Archiv, oder loescht sie wieder. */
    private static boolean zip(String name, Path ziel, boolean da) throws IOException {
        boolean neu = false;
        InputStream in = Natur.class.getResourceAsStream(name);
        if (in == null) {
            throw new IOException(name + " fehlt im Modul");
        }
        try (ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                Path datei = ziel.resolve(e.getName());
                neu |= da ? schreiben(datei, zip.readAllBytes()) : Files.deleteIfExists(datei);
            }
        }
        return neu;
    }

    private static boolean schreiben(Path datei, byte[] daten) throws IOException {
        if (Files.exists(datei) && Arrays.equals(Files.readAllBytes(datei), daten)) {
            return false;
        }
        Files.createDirectories(datei.getParent());
        Files.write(datei, daten);
        return true;
    }

    @Override
    public void stopp(Kontext k) {
        beendet = true;
        Uebergang.an = false;
        Uebergang.laub = false;
        Uebergang.gras = false;
        Naehe.leeren();
        laub.weg();
        Minecraft mc = k.mc();
        if (!mc.isRunning()) {
            return; // Spiel wird beendet: Pack bleibt fuer den naechsten Start ausgewaehlt
        }
        PackRepository r = mc.getResourcePackRepository();
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        if (liste.remove(ID)) {
            r.setSelected(liste);
            mc.options.updateResourcePacks(r);
        }
    }
}
