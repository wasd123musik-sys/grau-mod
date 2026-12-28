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
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Legt das mitgelieferte Resource Pack in den Ordner "resourcepacks" und schaltet es an bzw. wieder aus. */
public final class Natur implements Modul {
    private static final String ORDNER = "Natur-Pack";
    private static final String ID = "file/" + ORDNER;

    private Schalter busch;
    private boolean buschGeladen;
    private Schalter gras;
    private boolean grasGeladen;
    private Schalter laubAn;
    private Regler laubZahl;
    private final Laub laub = new Laub();

    @Override
    public void start(Kontext k) throws IOException {
        busch = k.schalter("busch", "Buschige 3D-Blätter", true);
        gras = k.schalter("gras", "3D-Gras", true);
        laubAn = k.schalter("laub", "Loses Laub am Boden", true);
        laubZahl = k.regler("laubzahl", "Lose Blätter", 50, 800, 50, 300);
        k.jedenTick(mc -> {
            // Erst umstellen, wenn das Menue zu ist, damit nicht bei jedem Klick alles neu laedt
            laub.tick(mc, laubAn.an(), (int) laubZahl.wert());
            if ((busch.an() != buschGeladen || gras.an() != grasGeladen) && mc.gui.screen() == null && mc.gui.overlay() == null) {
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
        buschGeladen = busch.an();
        grasGeladen = gras.an();
        boolean neu = auspacken(mc.getResourcePackDirectory().resolve(ORDNER), buschGeladen, grasGeladen);
        PackRepository r = mc.getResourcePackRepository();
        boolean warAn = r.getSelectedIds().contains(ID);
        if (warAn && !neu) {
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
    private static boolean auspacken(Path ziel, boolean busch, boolean gras) throws IOException {
        int format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).major();
        String meta = "{\"pack\":{\"description\":\"Natur-Pack (Lade-Mod)\",\"min_format\":" + format
                + ",\"max_format\":" + format + "}}";
        boolean neu = schreiben(ziel.resolve("pack.mcmeta"), meta.getBytes(StandardCharsets.UTF_8));
        neu |= zip("/pack.zip", ziel, true);
        neu |= zip("/busch.zip", ziel, busch);
        neu |= zip("/gras.zip", ziel, gras);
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
