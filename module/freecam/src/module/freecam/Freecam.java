package module.freecam;

import com.mojang.blaze3d.platform.InputConstants;
import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Regler;
import de.lademod.api.Schalter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;

/**
 * Freie Kamera: Die Figur bleibt stehen, nur die Kamera fliegt. Es wird nichts gefaelscht an den Server
 * geschickt; Abbauen, Schlagen und Benutzen sind so lange gesperrt.
 */
public final class Freecam implements Modul {
    private Kontext k;
    private Regler tempo;
    private Schalter beiSchaden;

    private Kamera kamera;
    private Koerper koerper;
    private LocalPlayer spieler;
    private ClientLevel welt;
    private ClientInput alteEingabe;
    private boolean altesSmartCull;
    private float leben;
    private Vec3 schwung = Vec3.ZERO;

    @Override
    public void start(Kontext k) {
        this.k = k;
        tempo = k.regler("tempo", "Kamera-Tempo", 0.5, 10, 0.5, 1);
        beiSchaden = k.schalter("schaden", "Zurück, wenn du getroffen wirst", true);
        k.taste("umschalten", "Freecam an/aus", InputConstants.KEY_BACKSLASH, this::umschalten);
        k.amTickAnfang(this::eingabenSperren);
        k.jedenTick(this::tick);
    }

    private void umschalten() {
        if (kamera != null) {
            aus();
            k.meldung("§cFreecam: AUS");
            return;
        }
        LocalPlayer p = k.mc().player;
        if (p == null || !p.isAlive()) {
            return;
        }
        if (!k.hatRechte()) {
            k.meldung("§cFreecam geht hier nur mit OP-Rechten");
            return;
        }
        // Mitten im Fallen wuerde die Figur fuer den Server in der Luft haengen bleiben
        if (!p.onGround() && !p.isInWater() && !p.isPassenger() && !p.getAbilities().flying) {
            k.meldung("§cStell dich erst auf den Boden");
            return;
        }
        an(p);
        k.meldung("§aFreecam: AN §7(Sprinten = schneller)");
    }

    private void an(LocalPlayer p) {
        Minecraft mc = k.mc();
        spieler = p;
        welt = mc.level;
        leben = p.getHealth();
        schwung = Vec3.ZERO;

        kamera = new Kamera(welt, p);
        alteEingabe = p.input;
        p.input = new ClientInput(); // Figur bekommt keine Lauf-Tasten mehr
        p.setSprinting(false);

        koerper = new Koerper(welt, p);
        welt.addEntity(koerper);

        altesSmartCull = mc.smartCull;
        mc.smartCull = false; // sonst fehlen Teile der Welt, wenn die Kamera in einem Block steckt
        mc.setCameraEntity(kamera);
        haende(p, -60f);
    }

    private void aus() {
        if (kamera == null) {
            return;
        }
        Minecraft mc = k.mc();
        kamera = null;
        mc.smartCull = altesSmartCull;
        if (koerper != null) {
            welt.removeEntity(koerper.getId(), Entity.RemovalReason.DISCARDED);
        }
        spieler.input = alteEingabe;
        haende(spieler, 0f);
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        koerper = null;
        spieler = null;
        welt = null;
        alteEingabe = null;
    }

    /** Von der Kamera aus darf nichts abgebaut, geschlagen, benutzt oder weggeworfen werden. */
    private void eingabenSperren(Minecraft mc) {
        if (kamera == null) {
            return;
        }
        Options o = mc.options;
        for (KeyMapping t : new KeyMapping[]{o.keyAttack, o.keyUse, o.keyPickItem, o.keyDrop}) {
            while (t.consumeClick()) {
                // nur verwerfen
            }
            t.setDown(false);
        }
    }

    private void tick(Minecraft mc) {
        if (kamera == null) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p != spieler || mc.level != welt || mc.getCameraEntity() != kamera || !p.isAlive()) {
            aus(); // gestorben, andere Welt oder Server verlassen
            return;
        }
        if (!k.hatRechte()) {
            aus();
            k.meldung("§cKeine OP-Rechte mehr, Freecam ist aus");
            return;
        }
        if (beiSchaden.an() && p.getHealth() < leben) {
            aus();
            k.meldung("§cDu wurdest getroffen! Freecam ist aus");
            return;
        }
        leben = p.getHealth();

        koerper.angleichen(p);
        haende(p, -60f);
        bewegen(mc.options);
    }

    private void bewegen(Options o) {
        double vor = achse(o.keyUp, o.keyDown);
        double seite = achse(o.keyLeft, o.keyRight);
        double hoch = achse(o.keyJump, o.keyShift);
        Vec3 ziel = Vec3.ZERO;
        if (vor != 0 || seite != 0 || hoch != 0) {
            double r = Math.toRadians(kamera.getYRot());
            double sin = Math.sin(r);
            double cos = Math.cos(r);
            double v = 0.5 * tempo.wert() * (o.keySprint.isDown() ? 2.5 : 1);
            ziel = new Vec3(seite * cos - vor * sin, hoch, vor * cos + seite * sin).normalize().scale(v);
        }
        schwung = schwung.lerp(ziel, 0.5); // weich anfahren und bremsen
        kamera.weiter(schwung);
    }

    private static double achse(KeyMapping plus, KeyMapping minus) {
        return (plus.isDown() ? 1 : 0) - (minus.isDown() ? 1 : 0);
    }

    /** Eigene Haende aus dem Bild schieben (nur Anzeige). Klappt das nicht, sind sie halt zu sehen. */
    private static void haende(LocalPlayer p, float hoehe) {
        try {
            for (String name : new String[]{"mainHandHeight", "oMainHandHeight", "offHandHeight", "oOffHandHeight"}) {
                Field f = FirstPersonHandsAndItems.class.getDeclaredField(name);
                f.setAccessible(true);
                f.setFloat(p.firstPersonHandsAndItems(), hoehe);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // nur Optik
        }
    }

    @Override
    public void stopp(Kontext k) {
        aus();
    }
}
