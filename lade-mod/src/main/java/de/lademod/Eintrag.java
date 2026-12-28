package de.lademod;

import de.lademod.api.Kontext;
import de.lademod.api.Modul;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import java.util.TreeMap;

/** Alles, was die Lade-Mod ueber ein Modul weiss. */
public final class Eintrag {
    public final String id;
    /** So liegt es gerade auf GitHub (null = dort nicht mehr da oder noch nicht nachgesehen). */
    Info online;
    /** So ist es installiert (null = nicht installiert). */
    Info lokal;
    /** Soll laufen, auch nach dem naechsten Spielstart. */
    boolean an;
    /** Dieser Stand wurde schon mit Nein beantwortet. */
    String abgelehnt = "";
    boolean laedt;
    String fehler = "";
    String fehlerLang = "";
    final Map<String, String> werte = new TreeMap<>();

    Modul modul;
    Kontext kontext;

    Eintrag(String id) {
        this.id = id;
    }

    public Info info() {
        return online != null ? online : lokal;
    }

    public String name() {
        Info i = info();
        return i == null ? id : i.name();
    }

    public boolean installiert() {
        return lokal != null;
    }

    public boolean laeuft() {
        return modul != null;
    }

    public boolean updateDa() {
        return lokal != null && online != null && !online.stand().equals(lokal.stand());
    }

    /** Muss noch gefragt werden? */
    public boolean fragen() {
        return online != null && !laedt && !online.stand().equals(abgelehnt)
                && (lokal == null || updateDa());
    }

    public boolean hatFehler() {
        return !fehler.isEmpty();
    }

    void setzeFehler(Throwable t) {
        String m = t.getMessage();
        fehler = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
        if (fehler.length() > 200) {
            fehler = fehler.substring(0, 200);
        }
        StringWriter w = new StringWriter();
        t.printStackTrace(new PrintWriter(w));
        String[] zeilen = w.toString().split("\\R");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(25, zeilen.length); i++) {
            b.append(zeilen[i]).append('\n');
        }
        fehlerLang = b.toString();
    }

    void fehlerWeg() {
        fehler = "";
        fehlerLang = "";
    }
}
