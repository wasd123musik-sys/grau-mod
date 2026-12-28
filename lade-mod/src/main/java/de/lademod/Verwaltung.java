package de.lademod;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Herz der Lade-Mod: nachsehen, fragen, laden, ausschalten, deinstallieren. Zustand nur im Spiel-Thread. */
public final class Verwaltung {
    /** Hoechste Modul-Schnittstelle, die diese Lade-Mod kann. */
    public static final int API = 1;
    private static final int SEKUNDEN = 30;
    /** So lange (Ticks) muss das Spiel nach dem Start laufen, bis ein Absturz nicht mehr den Modulen angelastet wird. */
    private static final int SICHER_NACH_TICKS = 200;

    private static final Map<String, Eintrag> eintraege = new TreeMap<>();
    private static final ScheduledExecutorService NETZ = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Lade-Mod GitHub");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicBoolean prueft = new AtomicBoolean();

    private static volatile String stand = "";
    private static long letztePruefung = 0;
    private static String netzFehler = "";
    private static int aenderung = 0;
    private static boolean speichernNoetig = false;
    private static int ticks = 0;
    private static boolean startMarke = false;
    private static boolean sicherheitsStart = false;

    private Verwaltung() {
    }

    // ------------------------------------------------------------------ Dateien

    private static Path ordner() {
        return FabricLoader.getInstance().getConfigDir().resolve("lademod");
    }

    private static Path jar(String id) {
        return ordner().resolve("module").resolve(id + ".jar");
    }

    private static Path marke() {
        return ordner().resolve("start-laeuft.txt");
    }

    private static void schreiben(Path ziel, byte[] daten) throws IOException {
        Files.createDirectories(ziel.getParent());
        Path neu = ziel.resolveSibling(ziel.getFileName() + ".neu");
        Files.write(neu, daten);
        Files.move(neu, ziel, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void statusLesen() {
        Path d = ordner().resolve("status.json");
        if (!Files.exists(d)) {
            return;
        }
        try {
            JsonObject o = JsonParser.parseString(Files.readString(d)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("module").entrySet()) {
                JsonObject m = e.getValue().getAsJsonObject();
                Eintrag x = new Eintrag(e.getKey());
                if (m.has("lokal")) {
                    Info i = Info.lesen(m.getAsJsonObject("lokal"));
                    if (i.id().equals(x.id)) {
                        x.lokal = i;
                    }
                }
                x.an = m.get("an").getAsBoolean();
                x.abgelehnt = m.get("abgelehnt").getAsString();
                for (Map.Entry<String, JsonElement> w : m.getAsJsonObject("werte").entrySet()) {
                    x.werte.put(w.getKey(), w.getValue().getAsString());
                }
                eintraege.put(x.id, x);
            }
        } catch (Exception ex) {
            LadeModClient.LOG.error("status.json ist kaputt, fange neu an", ex);
            eintraege.clear();
        }
    }

    private static void statusSchreiben() {
        speichernNoetig = false;
        JsonObject alle = new JsonObject();
        for (Eintrag x : eintraege.values()) {
            JsonObject m = new JsonObject();
            if (x.lokal != null) {
                m.add("lokal", x.lokal.schreiben());
            }
            m.addProperty("an", x.an);
            m.addProperty("abgelehnt", x.abgelehnt);
            JsonObject w = new JsonObject();
            x.werte.forEach(w::addProperty);
            m.add("werte", w);
            alle.add(x.id, m);
        }
        JsonObject o = new JsonObject();
        o.add("module", alle);
        try {
            schreiben(ordner().resolve("status.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(o).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LadeModClient.LOG.error("status.json konnte nicht gespeichert werden", e);
        }
    }

    private static void geaendert() {
        aenderung++;
        speichernNoetig = true;
    }

    // ------------------------------------------------------------------ Start, Ende, Tick

    static void spielGestartet() {
        installierteStarten();
        NETZ.scheduleWithFixedDelay(Verwaltung::nachsehen, 1, SEKUNDEN, TimeUnit.SECONDS);
    }

    /** Nur fuer den automatischen Test: alles vergessen und wie nach einem Neustart von der Platte lesen. */
    static void neustartNachstellen() {
        eintraege.values().forEach(Verwaltung::stoppen);
        statusSchreiben();
        eintraege.clear();
        stand = "";
        installierteStarten();
    }

    private static void installierteStarten() {
        statusLesen();
        try {
            Files.createDirectories(ordner());
            sicherheitsStart = Files.exists(marke());
            Files.writeString(marke(), "Wird geloescht, sobald das Spiel sicher laeuft.");
            startMarke = true;
        } catch (IOException e) {
            LadeModClient.LOG.warn("Start-Marke geht nicht", e);
        }
        for (Eintrag x : List.copyOf(eintraege.values())) {
            if (x.lokal == null || !x.an) {
                continue;
            }
            if (sicherheitsStart) {
                x.an = false;
                x.fehler = "Spiel ist beim letzten Start abgestürzt, darum erst mal aus";
                continue;
            }
            try {
                byte[] daten = Files.readAllBytes(jar(x.id));
                if (!GitHub.sha256(daten).equals(x.lokal.sha256())) {
                    throw new IOException("Gespeicherte Datei ist beschaedigt, bitte neu laden");
                }
                starten(x, daten);
            } catch (Throwable t) {
                gescheitert(x, t);
            }
        }
        geaendert();
    }

    static void spielEndet() {
        for (Eintrag x : eintraege.values()) {
            stoppen(x);
        }
        statusSchreiben();
        markeWeg();
        NETZ.shutdownNow();
    }

    private static void markeWeg() {
        if (startMarke) {
            startMarke = false;
            try {
                Files.deleteIfExists(marke());
            } catch (IOException e) {
                LadeModClient.LOG.warn("Start-Marke konnte nicht geloescht werden", e);
            }
        }
    }

    static void tick(Minecraft mc, boolean anfang) {
        for (Eintrag x : List.copyOf(eintraege.values())) {
            if (x.kontext != null) {
                x.kontext.tick(mc, anfang);
            }
        }
        if (anfang) {
            return;
        }
        ticks++;
        if (ticks == SICHER_NACH_TICKS) {
            markeWeg();
        }
        if (speichernNoetig && ticks % 20 == 0) {
            statusSchreiben();
        }
    }

    static void zeichnen(GuiGraphicsExtractor g, Minecraft mc) {
        for (Eintrag x : List.copyOf(eintraege.values())) {
            if (x.kontext != null) {
                x.kontext.zeichnen(g, mc);
            }
        }
    }

    public static void tasteGedrueckt(int code) {
        for (Eintrag x : List.copyOf(eintraege.values())) {
            if (x.kontext != null) {
                x.kontext.tasteGedrueckt(code);
            }
        }
    }

    static boolean befehl(String zeile) {
        for (Eintrag x : List.copyOf(eintraege.values())) {
            if (x.kontext != null && x.kontext.befehlAusfuehren(zeile)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ GitHub

    /** Laeuft im Netz-Thread. Darf nie eine Ausnahme werfen, sonst hoert das Nachsehen auf. */
    private static void nachsehen() {
        if (!prueft.compareAndSet(false, true)) {
            return;
        }
        try {
            String neu = GitHub.neuesterStand();
            List<Info> liste = neu.equals(stand) ? null : GitHub.index(neu);
            Minecraft.getInstance().execute(() -> {
                boolean warFehler = !netzFehler.isEmpty();
                netzFehler = "";
                letztePruefung = System.currentTimeMillis();
                if (liste != null) {
                    stand = neu;
                    uebernehmen(liste);
                } else if (warFehler) {
                    aenderung++;
                }
            });
        } catch (Throwable t) {
            if (t instanceof InterruptedException) {
                return;
            }
            String text = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            LadeModClient.LOG.warn("GitHub nicht erreichbar: {}", t.toString());
            Minecraft.getInstance().execute(() -> {
                letztePruefung = System.currentTimeMillis();
                netzFehler = text;
                aenderung++;
            });
        } finally {
            prueft.set(false);
        }
    }

    private static void uebernehmen(List<Info> liste) {
        Map<String, Info> neu = new HashMap<>();
        for (Info i : liste) {
            neu.put(i.id(), i);
            eintraege.computeIfAbsent(i.id(), Eintrag::new);
        }
        for (Eintrag x : eintraege.values()) {
            x.online = neu.get(x.id);
        }
        // Auf GitHub geloescht und nicht installiert: aus der Liste nehmen
        eintraege.values().removeIf(x -> x.online == null && x.lokal == null && !x.laedt);
        geaendert();
    }

    static void jetztPruefen() {
        NETZ.execute(Verwaltung::nachsehen);
    }

    // ------------------------------------------------------------------ Laden und Entladen

    /** Ja gedrueckt bzw. "Laden" oder "Update" im Menue. */
    static void installieren(Eintrag x) {
        Info info = x.online;
        if (info == null || x.laedt) {
            return;
        }
        if (info.api() > API) {
            x.fehler = "Braucht eine neuere Lade-Mod";
            x.abgelehnt = info.stand();
            geaendert();
            hinweis("§c" + info.name() + " braucht eine neuere Lade-Mod");
            return;
        }
        String vonStand = stand;
        x.laedt = true;
        aenderung++;
        hinweis("§7" + info.name() + " wird geladen ...");
        NETZ.execute(() -> {
            try {
                byte[] daten = GitHub.modul(vonStand, info);
                Minecraft.getInstance().execute(() -> eingetroffen(x, info, daten));
            } catch (Throwable t) {
                Minecraft.getInstance().execute(() -> {
                    x.laedt = false;
                    // Kein Netz: merken, damit nicht sofort wieder gefragt wird; im Menue geht es jederzeit
                    x.abgelehnt = info.stand();
                    x.setzeFehler(t);
                    geaendert();
                    hinweis("§cLaden ging nicht: " + x.fehler);
                });
            }
        });
    }

    private static void eingetroffen(Eintrag x, Info info, byte[] daten) {
        x.laedt = false;
        stoppen(x);
        boolean update = x.lokal != null;
        try {
            schreiben(jar(x.id), daten);
            x.lokal = info;
            x.abgelehnt = "";
            starten(x, daten);
            hinweis("§a" + info.name() + (update ? " ist aktualisiert" : " läuft"));
        } catch (Throwable t) {
            gescheitert(x, t);
        }
        geaendert();
    }

    private static void starten(Eintrag x, byte[] daten) throws Throwable {
        x.fehlerWeg();
        Kontext k = new Kontext(new Kontext.Halter() {
            @Override
            public String wert(String schluessel) {
                return x.werte.get(schluessel);
            }

            @Override
            public void merken(String schluessel, String wert) {
                x.werte.put(schluessel, wert);
                speichernNoetig = true;
            }

            @Override
            public void fehler(Throwable t) {
                imBetriebGescheitert(x, t);
            }
        });
        Modul m = new ModulKlassen(x.id, daten).erzeugen(x.lokal.klasse());
        try {
            m.start(k);
        } catch (Throwable t) {
            k.schliessen();
            throw t;
        }
        x.modul = m;
        x.kontext = k;
        x.an = true;
        LadeModClient.LOG.info("Modul {} {} laeuft", x.id, x.lokal.version());
    }

    private static void stoppen(Eintrag x) {
        Modul m = x.modul;
        Kontext k = x.kontext;
        x.modul = null;
        x.kontext = null;
        if (m == null) {
            return;
        }
        try {
            m.stopp(k);
        } catch (Throwable t) {
            LadeModClient.LOG.error("Modul {} beim Ausschalten", x.id, t);
        }
        k.schliessen();
    }

    private static void gescheitert(Eintrag x, Throwable t) {
        LadeModClient.LOG.error("Modul {} startet nicht", x.id, t);
        x.modul = null;
        x.kontext = null;
        x.an = false;
        x.setzeFehler(t);
        geaendert();
        hinweis("§c" + x.name() + " startet nicht. Mehr im Menü");
    }

    private static void imBetriebGescheitert(Eintrag x, Throwable t) {
        if (x.modul == null) {
            return;
        }
        LadeModClient.LOG.error("Modul {} hatte einen Fehler", x.id, t);
        x.setzeFehler(t);
        x.an = false;
        stoppen(x);
        geaendert();
        hinweis("§c" + x.name() + " hatte einen Fehler und ist jetzt aus. Mehr im Menü");
    }

    /** Nein gedrueckt: bleibt im Menue sichtbar, es wird nur nicht mehr gefragt. */
    static void ablehnen(Eintrag x) {
        if (x.online != null) {
            x.abgelehnt = x.online.stand();
            geaendert();
        }
    }

    static void einschalten(Eintrag x) {
        if (x.lokal == null || x.laeuft()) {
            return;
        }
        try {
            byte[] daten = Files.readAllBytes(jar(x.id));
            if (!GitHub.sha256(daten).equals(x.lokal.sha256())) {
                throw new IOException("Gespeicherte Datei ist beschaedigt, bitte neu laden");
            }
            starten(x, daten);
        } catch (Throwable t) {
            gescheitert(x, t);
        }
        geaendert();
    }

    static void ausschalten(Eintrag x) {
        x.an = false;
        stoppen(x);
        geaendert();
    }

    /** Entfernt die Datei. Im Menue bleibt das Modul stehen, solange es auf GitHub liegt. */
    static void deinstallieren(Eintrag x) {
        stoppen(x);
        x.an = false;
        x.lokal = null;
        x.fehlerWeg();
        try {
            Files.deleteIfExists(jar(x.id));
        } catch (IOException e) {
            LadeModClient.LOG.warn("Datei von {} konnte nicht geloescht werden", x.id, e);
        }
        if (x.online != null) {
            x.abgelehnt = x.online.stand();
        } else {
            eintraege.remove(x.id);
        }
        geaendert();
    }

    // ------------------------------------------------------------------ Auskunft

    static void hinweis(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.gui.hud.setOverlayMessage(Component.literal(text), false);
        }
    }

    static Collection<Eintrag> alle() {
        List<Eintrag> l = new ArrayList<>(eintraege.values());
        l.sort(Comparator.comparing((Eintrag x) -> !x.fragen()).thenComparing(x -> !x.installiert())
                .thenComparing(x -> x.name().toLowerCase(Locale.GERMAN)));
        return l;
    }

    public static Eintrag finde(String id) {
        return eintraege.get(id);
    }

    /** Das naechste Modul, nach dem gefragt werden soll, oder null. */
    static Eintrag naechsteFrage() {
        for (Eintrag x : eintraege.values()) {
            if (x.fragen()) {
                return x;
            }
        }
        return null;
    }

    static int anzahlFragen() {
        int n = 0;
        for (Eintrag x : eintraege.values()) {
            if (x.fragen()) {
                n++;
            }
        }
        return n;
    }

    static int aenderungsNummer() {
        return aenderung;
    }

    static String netzText() {
        if (letztePruefung == 0) {
            return "§7GitHub: wird geprüft ...";
        }
        long s = (System.currentTimeMillis() - letztePruefung) / 1000;
        String wann = s < 60 ? "vor " + s + " s" : "vor " + s / 60 + " min";
        return netzFehler.isEmpty() ? "§aMit GitHub verbunden §7(geprüft " + wann + ")"
                : "§cGitHub nicht erreichbar: §7" + netzFehler;
    }
}
