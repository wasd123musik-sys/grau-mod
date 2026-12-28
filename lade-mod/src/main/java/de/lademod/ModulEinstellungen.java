package de.lademod;

import com.mojang.blaze3d.platform.InputConstants;
import de.lademod.api.Kontext;
import de.lademod.api.Regler;
import de.lademod.api.Schalter;
import de.lademod.api.Taste;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Schalter, Regler und Tasten eines laufenden Moduls. */
final class ModulEinstellungen extends Screen {
    private static final int OBEN = 40;
    private static final int ZEILE = 24;

    private final Screen vorher;
    private final Eintrag eintrag;
    private final Kontext kontext;
    private Taste wartet;
    private int ersteZeile = 0;
    private int anzahl = 0;

    ModulEinstellungen(Screen vorher, Eintrag eintrag) {
        super(Component.literal(eintrag.name()));
        this.vorher = vorher;
        this.eintrag = eintrag;
        this.kontext = eintrag.kontext;
    }

    private int sichtbar() {
        return Math.max(1, (this.height - OBEN - 34) / ZEILE);
    }

    @Override
    protected void init() {
        List<Object> alle = new ArrayList<>();
        alle.addAll(kontext.alleSchalter());
        alle.addAll(kontext.alleRegler());
        alle.addAll(kontext.alleTasten());
        anzahl = alle.size();
        ersteZeile = Math.max(0, Math.min(ersteZeile, anzahl - sichtbar()));
        int b = Math.min(260, this.width - 20);
        int x = (this.width - b) / 2;
        for (int i = 0; i < sichtbar() && ersteZeile + i < anzahl; i++) {
            int y = OBEN + i * ZEILE;
            switch (alle.get(ersteZeile + i)) {
                case Schalter s -> this.addRenderableWidget(Button.builder(text(s), k -> {
                    s.umschalten();
                    k.setMessage(text(s));
                }).bounds(x, y, b, 20).build());
                case Regler r -> this.addRenderableWidget(new Leiste(x, y, b, r));
                case Taste t -> {
                    this.addRenderableWidget(Button.builder(text(t), k -> {
                        wartet = t;
                        this.rebuildWidgets();
                    }).bounds(x, y, b, 20).build());
                }
                default -> {
                }
            }
        }
        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), k -> this.onClose())
                .bounds(this.width / 2 - 60, this.height - 26, 120, 20).build());
    }

    private static Component text(Schalter s) {
        return Component.literal(s.name + ": " + (s.an() ? "§aAN" : "§cAUS"));
    }

    private Component text(Taste t) {
        return Component.literal(t == wartet ? "§e" + t.name + ": Taste drücken (Esc = keine)"
                : t.name + ": §b" + t.text());
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (wartet != null) {
            int code = InputConstants.getKey(e).getValue();
            wartet.setzen(code == InputConstants.KEY_ESCAPE ? Taste.KEINE : code);
            wartet = null;
            this.rebuildWidgets();
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int neu = Math.max(0, Math.min(ersteZeile - (int) Math.signum(dy), anzahl - sichtbar()));
        if (neu != ersteZeile) {
            ersteZeile = neu;
            this.rebuildWidgets();
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (eintrag.kontext != kontext) {
            this.onClose(); // Modul wurde inzwischen ausgeschaltet oder ersetzt
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mausX, int mausY, float delta) {
        super.extractRenderState(g, mausX, mausY, delta);
        g.centeredText(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(vorher);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Leiste extends AbstractSliderButton {
        private final Regler r;

        Leiste(int x, int y, int b, Regler r) {
            super(x, y, b, 20, Component.empty(), (r.wert() - r.min) / (r.max - r.min));
            this.r = r;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(r.name + ": " + r.text()));
        }

        @Override
        protected void applyValue() {
            r.setzen(r.min + this.value * (r.max - r.min));
        }
    }
}
