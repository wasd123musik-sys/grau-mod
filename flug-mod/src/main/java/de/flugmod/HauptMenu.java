package de.flugmod;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** V-Hauptmenue: Flug-Tempo-Leiste und Schalter fuer Auto-MLG, Kisten-ESP und Erz-X-Ray. */
public class HauptMenu extends Screen {
    private static final int BREITE = 200;

    public HauptMenu() {
        super(Component.literal("Flug-Mod Menü"));
    }

    @Override
    protected void init() {
        int x = this.width / 2 - BREITE / 2;
        int y = this.height / 2 - 60;

        this.addRenderableWidget(new TempoLeiste(x, y, BREITE, 20));
        y += 26;
        schalter(x, y, "Auto-MLG", () -> Einstellungen.autoMlg, w -> Einstellungen.autoMlg = w);
        y += 24;
        schalter(x, y, "Kisten-ESP", () -> Einstellungen.kistenEsp, w -> Einstellungen.kistenEsp = w);
        y += 24;
        schalter(x, y, "Erz-X-Ray", () -> Einstellungen.erzXray, w -> Einstellungen.erzXray = w);
        y += 30;
        this.addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> this.onClose())
                .bounds(this.width / 2 - 50, y, 100, 20)
                .build());
    }

    private void schalter(int x, int y, String name, Supplier<Boolean> lesen, Consumer<Boolean> setzen) {
        this.addRenderableWidget(Button.builder(text(name, lesen.get()), b -> {
            boolean neu = !lesen.get();
            setzen.accept(neu);
            b.setMessage(text(name, neu));
            Einstellungen.speichern();
        }).bounds(x, y, BREITE, 20).build());
    }

    private static Component text(String name, boolean an) {
        return Component.literal(name + ": " + (an ? "§aAN" : "§cAUS"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mausX, int mausY, float delta) {
        super.extractRenderState(g, mausX, mausY, delta);
        int mitte = this.width / 2;
        int oben = this.height / 2 - 60;
        g.centeredText(this.font, this.title, mitte, oben - 24, 0xFFFFFFFF);
        if (this.minecraft != null && !Erlaubnis.darf(this.minecraft)) {
            g.centeredText(this.font, Component.literal("§cKein OP auf diesem Server – alles ist gesperrt"),
                    mitte, oben - 12, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        Einstellungen.speichern();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static class TempoLeiste extends AbstractSliderButton {
        TempoLeiste(int x, int y, int breite, int hoehe) {
            super(x, y, breite, hoehe, Component.empty(), zuWert(Einstellungen.tempo));
            this.updateMessage();
        }

        private static double zuWert(float tempo) {
            return (tempo - Einstellungen.MIN) / (Einstellungen.MAX - Einstellungen.MIN);
        }

        private float tempo() {
            float t = (float) (Einstellungen.MIN + this.value * (Einstellungen.MAX - Einstellungen.MIN));
            return Math.round(t * 2f) / 2f; // in 0,5er-Schritten
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal("Flug-Tempo: " + tempo() + "x"));
        }

        @Override
        protected void applyValue() {
            Einstellungen.tempo = tempo();
        }
    }
}
