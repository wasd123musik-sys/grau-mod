package de.lademod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Die Frage oben links im Spiel. Haelt das Spiel nicht an und verdeckt nichts Wichtiges. */
final class Karte {
    private static final int BREITE = 200;
    private static final int RAND = 6;
    private static String gezeigt = "";

    private Karte() {
    }

    static void tick(Minecraft mc) {
        Eintrag x = mc.player == null ? null : Verwaltung.naechsteFrage();
        String jetzt = x == null ? "" : x.id + "/" + x.online.stand();
        if (!jetzt.equals(gezeigt)) {
            gezeigt = jetzt;
            if (x != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.2f));
            }
        }
    }

    static void zeichnen(GuiGraphicsExtractor g, Minecraft mc) {
        if (mc.gui.screen() != null) {
            return;
        }
        Eintrag x = Verwaltung.naechsteFrage();
        if (x == null) {
            return;
        }
        Info i = x.online;
        Font f = mc.font;
        boolean update = x.updateDa();
        String text = update && !i.neu().isEmpty() ? i.neu() : i.beschreibung();
        List<FormattedCharSequence> zeilen = f.split(Component.literal(text), BREITE - 2 * RAND);
        int n = Math.min(4, zeilen.size());
        int hoehe = RAND + 12 + n * 10 + 6 + 12 + RAND;
        int links = 6;
        int oben = 6;

        g.fill(links, oben, links + BREITE, oben + hoehe, 0xE0141820);
        g.fill(links, oben, links + 3, oben + hoehe, update ? 0xFFFFC857 : 0xFF4CD07D);

        int y = oben + RAND;
        g.text(f, (update ? "§eUpdate: §f" : "§aNeu: §f") + i.name() + " §7" + i.version(), links + RAND + 2, y, 0xFFFFFFFF);
        y += 12;
        for (int z = 0; z < n; z++) {
            g.text(f, zeilen.get(z), links + RAND + 2, y, 0xFFC8CED8);
            y += 10;
        }
        y += 6;
        String ja = "§a[" + LadeModClient.name(LadeModClient.ja) + "] §fLaden";
        String nein = "§c[" + LadeModClient.name(LadeModClient.nein) + "] §fNicht jetzt";
        g.text(f, ja, links + RAND + 2, y, 0xFFFFFFFF);
        g.text(f, nein, links + RAND + 2 + f.width(ja) + 14, y, 0xFFFFFFFF);
        int mehr = Verwaltung.anzahlFragen() - 1;
        if (mehr > 0) {
            String m = "+" + mehr;
            g.text(f, m, links + BREITE - RAND - f.width(m), y, 0xFF8D96A5);
        }
    }
}
