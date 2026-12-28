package de.lademod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;

import java.nio.file.Files;
import java.util.function.Predicate;

/** Spielt alles einmal durch: fragen, Ja, Nein, Menue, Fehler, Update, ausschalten, deinstallieren. */
public final class LadeModTest implements FabricClientGameTest {
    private ClientGameTestContext c;

    @Override
    public void runTest(ClientGameTestContext c) {
        this.c = c;
        c.takeScreenshot("0-titel");
        try (TestSingleplayerContext welt = c.worldBuilder().create()) {
            welt.getServer().runCommand("gamemode survival @a");
            welt.getServer().runCommand("time set 18000");
            welt.getServer().runCommand("effect give @a minecraft:resistance infinite 4 true");
            c.waitTicks(40);

            warte("Frage nach Fliegen", mc -> fragt("fliegen"));
            c.waitTicks(5);
            c.takeScreenshot("1-frage");

            // Ja
            c.getInput().pressKey(InputConstants.KEY_J);
            warte("Fliegen laeuft", mc -> laeuft("fliegen"));
            pruefe("Datei liegt da", datei("fliegen"));

            // Kaputtes Modul darf das Spiel nicht mitreissen
            warte("Frage nach Kaputt", mc -> fragt("kaputt"));
            c.getInput().pressKey(InputConstants.KEY_J);
            warte("Fehler erkannt", mc -> Verwaltung.finde("kaputt").hatFehler());
            pruefe("Kaputt ist aus", !laeuft("kaputt"));

            // Nein: bleibt im Menue, wird aber nicht mehr gefragt
            warte("Frage nach Licht", mc -> fragt("licht"));
            c.getInput().pressKey(InputConstants.KEY_N);
            warte("keine Frage mehr", mc -> Verwaltung.naechsteFrage() == null);
            pruefe("Licht nicht geladen", !laeuft("licht") && !datei("licht"));
            c.waitTicks(60);
            c.takeScreenshot("2-dunkel");

            c.getInput().pressKey(InputConstants.KEY_K);
            c.waitForScreen(LadeMenue.class);
            c.waitTicks(3);
            c.takeScreenshot("3-menue");
            c.clickScreenButton("§aLaden");
            warte("Licht laeuft", mc -> laeuft("licht"));
            c.waitTicks(3);
            c.takeScreenshot("4-menue-danach");
            c.runOnClient(mc -> LadeModClient.LOG.info("INFOS\n{}", LadeMenue.infos(mc)));
            c.runOnClient(mc -> mc.gui.setScreen(new ModulEinstellungen(null, Verwaltung.finde("fliegen"))));
            c.waitTicks(3);
            c.takeScreenshot("5-einstellungen");
            c.runOnClient(mc -> mc.gui.setScreen(null));
            c.waitTicks(60);
            c.takeScreenshot("6-hell");
            pruefe("Nachtsicht da", c.computeOnClient(mc -> mc.player.hasEffect(MobEffects.NIGHT_VISION)));
            c.getInput().pressKey(InputConstants.KEY_G);
            c.waitTicks(3);
            pruefe("Licht aus", !c.computeOnClient(mc -> mc.player.hasEffect(MobEffects.NIGHT_VISION)));
            c.getInput().pressKey(InputConstants.KEY_G);

            // Fliegen
            pruefe("vorher kein Fliegen", !c.computeOnClient(mc -> mc.player.getAbilities().mayfly));
            c.getInput().pressKey(InputConstants.KEY_H);
            c.waitTicks(3);
            pruefe("darf fliegen", c.computeOnClient(mc -> mc.player.getAbilities().mayfly));
            double y = c.computeOnClient(mc -> mc.player.getY());
            c.getInput().holdKeyFor(o -> o.keyJump, 2);
            c.waitTicks(2);
            c.getInput().holdKeyFor(o -> o.keyJump, 30);
            c.waitTicks(20);
            double hoch = c.computeOnClient(mc -> mc.player.getY()) - y;
            LadeModClient.LOG.info("Geflogen: {} Bloecke hoch", hoch);
            pruefe("fliegt und bleibt oben", hoch > 5 && c.computeOnClient(mc -> mc.player.getAbilities().flying));

            // Update: so tun, als waere eine alte Fassung installiert
            c.runOnClient(mc -> {
                Eintrag x = Verwaltung.finde("licht");
                Info i = x.lokal;
                x.lokal = new Info(i.id(), i.name(), i.beschreibung(), "0.9", "", i.klasse(), 1, i.minecraft(), i.sha256(), "alt");
            });
            warte("Frage nach Update", mc -> fragt("licht"));
            c.waitTicks(3);
            c.takeScreenshot("7-update");
            c.getInput().pressKey(InputConstants.KEY_J);
            warte("Update drin", mc -> laeuft("licht") && Verwaltung.finde("licht").lokal.version().equals("1.0"));

            // Ausschalten, einschalten, deinstallieren, wieder laden
            c.runOnClient(mc -> Verwaltung.ausschalten(Verwaltung.finde("fliegen")));
            pruefe("Fliegen ist weg", !c.computeOnClient(mc -> mc.player.getAbilities().mayfly));
            c.runOnClient(mc -> Verwaltung.einschalten(Verwaltung.finde("fliegen")));
            pruefe("Fliegen wieder da", laeuft("fliegen"));
            c.runOnClient(mc -> Verwaltung.deinstallieren(Verwaltung.finde("fliegen")));
            pruefe("deinstalliert", !laeuft("fliegen") && !datei("fliegen"));
            pruefe("steht noch in der Liste", Verwaltung.finde("fliegen") != null && Verwaltung.naechsteFrage() == null);
            c.getInput().pressKey(InputConstants.KEY_K);
            c.waitForScreen(LadeMenue.class);
            c.waitTicks(3);
            c.takeScreenshot("8-deinstalliert");
            c.runOnClient(mc -> Verwaltung.installieren(Verwaltung.finde("fliegen")));
            warte("Fliegen neu geladen", mc -> laeuft("fliegen"));
            c.runOnClient(mc -> mc.gui.setScreen(null));

            // Neustart: Installiertes laeuft wieder, Einstellungen bleiben
            c.runOnClient(mc -> {
                Verwaltung.finde("fliegen").kontext.alleRegler().get(0).setzen(4);
                Verwaltung.ausschalten(Verwaltung.finde("licht"));
                Verwaltung.neustartNachstellen();
            });
            pruefe("nach Neustart: Fliegen laeuft", laeuft("fliegen"));
            pruefe("nach Neustart: Tempo gemerkt", Verwaltung.finde("fliegen").kontext.alleRegler().get(0).wert() == 4);
            pruefe("nach Neustart: Licht installiert, aber aus", Verwaltung.finde("licht").installiert() && !laeuft("licht"));
            warte("nach Neustart: GitHub gelesen", mc -> Verwaltung.finde("licht").online != null);
            pruefe("nach Neustart: keine neue Frage", Verwaltung.naechsteFrage() == null);

            // Absturz beim Start: beim naechsten Mal bleibt alles aus
            c.runOnClient(mc -> Verwaltung.neustartNachstellen());
            pruefe("nach Absturz: alles aus", !laeuft("fliegen") && Verwaltung.finde("fliegen").hatFehler());
        }
        LadeModClient.LOG.info("ALLES BESTANDEN");
    }

    private static boolean fragt(String id) {
        Eintrag x = Verwaltung.naechsteFrage();
        return x != null && x.id.equals(id);
    }

    private static boolean laeuft(String id) {
        Eintrag x = Verwaltung.finde(id);
        return x != null && x.laeuft();
    }

    private static boolean datei(String id) {
        return Files.exists(FabricLoader.getInstance().getConfigDir().resolve("lademod/module/" + id + ".jar"));
    }

    private static void pruefe(String was, boolean ok) {
        if (!ok) {
            throw new AssertionError("Nicht bestanden: " + was);
        }
        LadeModClient.LOG.info("OK: {}", was);
    }

    /** Wartet in echter Zeit, weil GitHub nicht in Spiel-Ticks antwortet. */
    private void warte(String was, Predicate<Minecraft> bedingung) {
        long ende = System.currentTimeMillis() + 90_000;
        while (!c.computeOnClient(bedingung::test)) {
            if (System.currentTimeMillis() > ende) {
                throw new AssertionError("Zu lange gewartet auf: " + was);
            }
            c.waitTicks(2);
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        LadeModClient.LOG.info("OK: {}", was);
    }
}
