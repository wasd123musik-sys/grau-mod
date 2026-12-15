package de.flugmod;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Fenster mit der Leiste fuer die Fluggeschwindigkeit. */
public class TempoScreen extends Screen {
    public TempoScreen() {
        super(Component.literal("Flug-Geschwindigkeit"));
    }

    @Override
    protected void init() {
        int mitte = this.width / 2;
        int oben = this.height / 2;
        this.addRenderableWidget(new TempoLeiste(mitte - 100, oben - 20, 200, 20));
        this.addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> this.onClose())
                .bounds(mitte - 50, oben + 10, 100, 20)
                .build());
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
