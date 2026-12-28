package de.lademod.api;

import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Darueber meldet ein Modul alles an, was es braucht. Die Lade-Mod raeumt beim Ausschalten auf.
 * Alle Aufrufe laufen im normalen Spiel-Thread.
 */
public final class Kontext {
    /** Verbindung zur Lade-Mod (Werte speichern, Fehler melden). */
    public interface Halter {
        String wert(String schluessel);

        void merken(String schluessel, String wert);

        void fehler(Throwable t);
    }

    private final Halter halter;
    private final List<Consumer<Minecraft>> tickAnfang = new ArrayList<>();
    private final List<Consumer<Minecraft>> tickEnde = new ArrayList<>();
    private final List<BiConsumer<GuiGraphicsExtractor, Minecraft>> anzeigen = new ArrayList<>();
    private final List<Runnable> beimBeenden = new ArrayList<>();
    private final Map<String, Consumer<String>> befehle = new TreeMap<>();
    private final List<Schalter> schalter = new ArrayList<>();
    private final List<Regler> regler = new ArrayList<>();
    private final List<Taste> tasten = new ArrayList<>();
    private volatile boolean aktiv = true;

    public Kontext(Halter halter) {
        this.halter = halter;
    }

    // ---------------------------------------------------------------- fuer Module

    public Minecraft mc() {
        return Minecraft.getInstance();
    }

    public void amTickAnfang(Consumer<Minecraft> aktion) {
        tickAnfang.add(aktion);
    }

    /** 20-mal pro Sekunde, auch ausserhalb einer Welt (dann ist mc.player null). */
    public void jedenTick(Consumer<Minecraft> aktion) {
        tickEnde.add(aktion);
    }

    /** Auf den Bildschirm zeichnen (nur in einer Welt, nicht bei F1). */
    public void anzeige(BiConsumer<GuiGraphicsExtractor, Minecraft> zeichner) {
        anzeigen.add(zeichner);
    }

    /** Taste mit Standardbelegung (InputConstants.KEY_...), reagiert nur im Spiel, nicht in Menues. */
    public Taste taste(String id, String name, int standard, Runnable beimDruecken) {
        Taste t = new Taste(this, id, name, standard, beimDruecken);
        tasten.add(t);
        return t;
    }

    public Schalter schalter(String id, String name, boolean standard) {
        Schalter s = new Schalter(this, id, name, standard);
        schalter.add(s);
        return s;
    }

    public Regler regler(String id, String name, double min, double max, double schritt, double standard) {
        Regler r = new Regler(this, id, name, min, max, schritt, standard);
        regler.add(r);
        return r;
    }

    /** Eigener Befehl, z. B. "hallo" fuer /hallo. Bekommt den Text dahinter. Geht nie an den Server. */
    public void befehl(String wort, Consumer<String> aktion) {
        befehle.put(wort.toLowerCase(Locale.ROOT), aktion);
    }

    /**
     * Beliebiges Fabric-Ereignis. Nach dem Ausschalten kommt nichts mehr beim Modul an; Ereignisse mit
     * Rueckgabe antworten dann mit true (erlauben) bzw. InteractionResult.PASS.
     */
    public <T> void ereignis(Event<T> ereignis, Class<T> typ, T zuhoerer) {
        List<T> ziel = new ArrayList<>(List.of(zuhoerer));
        beimBeenden.add(ziel::clear);
        Object p = Proxy.newProxyInstance(typ.getClassLoader(), new Class<?>[]{typ}, (proxy, methode, args) -> {
            if (methode.getDeclaringClass() == Object.class) {
                return switch (methode.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "Lade-Mod-Ereignis " + typ.getSimpleName();
                };
            }
            if (!aktiv || ziel.isEmpty()) {
                return neutral(methode, args);
            }
            try {
                return methode.invoke(ziel.get(0), args);
            } catch (InvocationTargetException e) {
                halter.fehler(e.getCause());
                return neutral(methode, args);
            }
        });
        ereignis.register(typ.cast(p));
    }

    private static Object neutral(Method m, Object[] args) {
        Class<?> r = m.getReturnType();
        if (r == void.class) {
            return null;
        }
        if (r == boolean.class) {
            return true;
        }
        if (r == net.minecraft.world.InteractionResult.class) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        // Ereignisse, die etwas veraendern duerfen: den Wert unveraendert zurueckgeben
        if (args != null) {
            for (Object a : args) {
                if (r.isInstance(a)) {
                    return a;
                }
            }
        }
        return null;
    }

    public void beimBeenden(Runnable aktion) {
        beimBeenden.add(aktion);
    }

    /** Kurze Meldung ueber der Hotbar. */
    public void meldung(String text) {
        mc().gui.hud.setOverlayMessage(Component.literal(text), false);
    }

    /** Einzelspieler immer, auf Servern nur mit OP. */
    public boolean hatRechte() {
        Minecraft mc = mc();
        if (mc.getSingleplayerServer() != null) {
            return true;
        }
        LocalPlayer p = mc.player;
        return p != null && p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public String wert(String schluessel) {
        return halter.wert(schluessel);
    }

    public void merken(String schluessel, String wert) {
        halter.merken(schluessel, wert);
    }

    // ---------------------------------------------------------------- fuer die Lade-Mod

    public List<Schalter> alleSchalter() {
        return List.copyOf(schalter);
    }

    public List<Regler> alleRegler() {
        return List.copyOf(regler);
    }

    public List<Taste> alleTasten() {
        return List.copyOf(tasten);
    }

    public boolean hatEinstellungen() {
        return !schalter.isEmpty() || !regler.isEmpty() || !tasten.isEmpty();
    }

    private void sicher(Runnable r) {
        if (!aktiv) {
            return;
        }
        try {
            r.run();
        } catch (Throwable t) {
            halter.fehler(t);
        }
    }

    public void tick(Minecraft mc, boolean anfang) {
        for (Consumer<Minecraft> a : List.copyOf(anfang ? tickAnfang : tickEnde)) {
            sicher(() -> a.accept(mc));
        }
    }

    public void zeichnen(GuiGraphicsExtractor g, Minecraft mc) {
        for (BiConsumer<GuiGraphicsExtractor, Minecraft> a : List.copyOf(anzeigen)) {
            sicher(() -> a.accept(g, mc));
        }
    }

    public void tasteGedrueckt(int code) {
        for (Taste t : List.copyOf(tasten)) {
            if (t.code() == code && t.beimDruecken != null) {
                sicher(t.beimDruecken);
            }
        }
    }

    /** true, wenn das Modul den Befehl kannte. */
    public boolean befehlAusfuehren(String zeile) {
        String[] teile = zeile.trim().split("\\s+", 2);
        Consumer<String> a = befehle.get(teile[0].toLowerCase(Locale.ROOT));
        if (a == null || !aktiv) {
            return false;
        }
        sicher(() -> a.accept(teile.length > 1 ? teile[1] : ""));
        return true;
    }

    public void schliessen() {
        for (Runnable r : List.copyOf(beimBeenden)) {
            try {
                r.run();
            } catch (Throwable t) {
                halter.fehler(t);
            }
        }
        aktiv = false;
        tickAnfang.clear();
        tickEnde.clear();
        anzeigen.clear();
        befehle.clear();
        tasten.clear();
        beimBeenden.clear();
    }
}
