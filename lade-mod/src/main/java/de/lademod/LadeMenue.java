package de.lademod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Liste aller Module: laden, aktualisieren, an/aus, einstellen, deinstallieren. */
public final class LadeMenue extends Screen {
    private static final int ZEILE = 46;
    private static final int OBEN = 40;
    private static final int UNTEN = 34;

    private final Screen vorher;
    private List<Eintrag> liste = List.of();
    private int ersteZeile = 0;
    private int gebautBei = -1;
    private String kopiert = "";

    public LadeMenue(Screen vorher) {
        super(Component.literal("Lade-Mod"));
        this.vorher = vorher;
    }

    private int breite() {
        return Math.min(380, this.width - 16);
    }

    private int links() {
        return (this.width - breite()) / 2;
    }

    private int sichtbar() {
        return Math.max(1, (this.height - OBEN - UNTEN) / ZEILE);
    }

    @Override
    protected void init() {
        gebautBei = Verwaltung.aenderungsNummer();
        liste = new ArrayList<>(Verwaltung.alle());
        ersteZeile = Math.max(0, Math.min(ersteZeile, liste.size() - sichtbar()));

        int rechts = links() + breite() - 6;
        for (int i = 0; i < sichtbar() && ersteZeile + i < liste.size(); i++) {
            Eintrag x = liste.get(ersteZeile + i);
            int y = OBEN + i * ZEILE;
            knoepfe(x, rechts, y);
        }

        int y = this.height - 26;
        int b = Math.min(110, (breite() - 8) / 3);
        int x0 = this.width / 2 - (3 * b + 8) / 2;
        this.addRenderableWidget(Button.builder(Component.literal("Jetzt prüfen"), k -> Verwaltung.jetztPruefen())
                .bounds(x0, y, b, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(kopiert.isEmpty() ? "Infos kopieren" : kopiert), k -> {
            this.minecraft.keyboardHandler.setClipboard(infos(this.minecraft));
            kopiert = "§aKopiert";
            k.setMessage(Component.literal(kopiert));
        }).bounds(x0 + b + 4, y, b, 20)
                .tooltip(Tooltip.create(Component.literal("Kopiert Position, Module und Fehler. Füg das im Chat bei Claude ein.")))
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("Fertig"), k -> this.onClose())
                .bounds(x0 + 2 * (b + 4), y, b, 20).build());
    }

    private void knoepfe(Eintrag x, int rechts, int y) {
        // Obere Reihe: laden, aktualisieren oder an/aus. Untere Reihe: einstellen und deinstallieren.
        int w = 84;
        int oben = y + 2;
        int unten = y + 23;
        if (x.laedt) {
            Button b = Button.builder(Component.literal("Lädt ..."), k -> {
            }).bounds(rechts - w, oben, w, 18).build();
            b.active = false;
            this.addRenderableWidget(b);
            return;
        }
        if (!x.installiert()) {
            knopf("§aLaden", rechts - w, oben, w, () -> Verwaltung.installieren(x));
            if (x.fragen()) {
                knopf("Nicht jetzt", rechts - w, unten, w, () -> Verwaltung.ablehnen(x));
            }
            return;
        }
        if (x.laeuft()) {
            knopf("Ausschalten", rechts - w, oben, w, () -> Verwaltung.ausschalten(x));
        } else {
            knopf("§aEinschalten", rechts - w, oben, w, () -> Verwaltung.einschalten(x));
        }
        knopf("§cDeinstallieren", rechts - w, unten, w, () -> Verwaltung.deinstallieren(x));
        if (x.updateDa()) {
            knopf("§eUpdate", rechts - 2 * w - 3, oben, w, () -> Verwaltung.installieren(x));
        }
        if (x.kontext != null && x.kontext.hatEinstellungen()) {
            knopf("Einstellen", rechts - 2 * w - 3, x.updateDa() ? unten : oben, w,
                    () -> this.minecraft.gui.setScreen(new ModulEinstellungen(this, x)));
        }
    }

    private void knopf(String text, int x, int y, int b, Runnable aktion) {
        this.addRenderableWidget(Button.builder(Component.literal(text), k -> aktion.run()).bounds(x, y, b, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (gebautBei != Verwaltung.aenderungsNummer()) {
            this.rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int neu = Math.max(0, Math.min(ersteZeile - (int) Math.signum(dy), liste.size() - sichtbar()));
        if (neu != ersteZeile) {
            ersteZeile = neu;
            this.rebuildWidgets();
        }
        return true;
    }

    private static String zustand(Eintrag x) {
        if (x.laedt) {
            return "§7wird geladen";
        }
        if (x.hatFehler()) {
            return "§cFehler";
        }
        if (x.updateDa()) {
            return "§eUpdate da";
        }
        if (x.laeuft()) {
            return "§aläuft";
        }
        if (x.installiert()) {
            return "§7aus";
        }
        return x.fragen() ? "§bneu" : "§7nicht geladen";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mausX, int mausY, float delta) {
        super.extractBackground(g, mausX, mausY, delta);
        for (int i = 0; i < sichtbar() && ersteZeile + i < liste.size(); i++) {
            Eintrag x = liste.get(ersteZeile + i);
            int y = OBEN + i * ZEILE;
            int l = links();
            int farbe = x.hatFehler() ? 0xFFE05252 : x.fragen() ? 0xFF4CB8E8 : x.laeuft() ? 0xFF4CD07D : 0xFF5A6270;
            g.fill(l, y, l + breite(), y + ZEILE - 4, 0xB0141820);
            g.fill(l, y, l + 3, y + ZEILE - 4, farbe);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mausX, int mausY, float delta) {
        super.extractRenderState(g, mausX, mausY, delta);
        g.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        g.centeredText(this.font, this.font.plainSubstrByWidth(Verwaltung.netzText(), breite()), this.width / 2, 24, 0xFFFFFFFF);

        if (liste.isEmpty()) {
            g.centeredText(this.font, "Noch keine Module da.", this.width / 2, this.height / 2 - 10, 0xFFFFFFFF);
            g.centeredText(this.font, "§7Sag Claude im Chat, was du haben willst.", this.width / 2, this.height / 2 + 4, 0xFFFFFFFF);
        }
        for (int i = 0; i < sichtbar() && ersteZeile + i < liste.size(); i++) {
            Eintrag x = liste.get(ersteZeile + i);
            Info info = x.installiert() && !x.updateDa() ? x.lokal : x.info();
            int y = OBEN + i * ZEILE + 4;
            int l = links() + 9;
            boolean zweiSpalten = x.installiert() && !x.laedt
                    && (x.updateDa() || (x.kontext != null && x.kontext.hatEinstellungen()));
            int platz = breite() - 9 - 6 - (zweiSpalten ? 2 * 84 + 3 : 84) - 6;
            g.text(this.font, this.font.plainSubstrByWidth("§f" + info.name() + " §7" + info.version() + "  " + zustand(x), platz),
                    l, y, 0xFFFFFFFF);
            String text = x.hatFehler() ? "§c" + x.fehler : info.beschreibung();
            List<FormattedCharSequence> z = this.font.split(Component.literal(text), platz);
            for (int n = 0; n < Math.min(3, z.size()); n++) {
                g.text(this.font, z.get(n), l, y + 11 + n * 9, 0xFFB4BBC7);
            }
        }
        if (liste.size() > sichtbar()) {
            int h = this.height - OBEN - UNTEN;
            int griff = Math.max(12, h * sichtbar() / liste.size());
            int y = OBEN + (h - griff) * ersteZeile / (liste.size() - sichtbar());
            g.fill(links() + breite() + 2, y, links() + breite() + 5, y + griff, 0xFF8D96A5);
        }
    }

    /** Text fuer den Chat mit Claude: wo bin ich, was laeuft, welche Fehler gab es. */
    static String infos(Minecraft mc) {
        StringBuilder b = new StringBuilder("Lade-Mod ")
                .append(FabricLoader.getInstance().getModContainer("lademod")
                        .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?"))
                .append(", Minecraft ").append(SharedConstants.getCurrentVersion().name()).append('\n');
        if (mc.player != null && mc.level != null) {
            b.append(String.format(Locale.ROOT, "Position: %.1f %.1f %.1f, Welt: %s, %s, Modus: %s%n",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.level.dimension().identifier(),
                    mc.getSingleplayerServer() != null ? "Einzelspieler" : "Server",
                    mc.gameMode == null ? "?" : mc.gameMode.getPlayerMode().getName()));
        }
        b.append(Verwaltung.netzText().replaceAll("§.", "")).append('\n');
        for (Eintrag x : Verwaltung.alle()) {
            Info i = x.lokal != null ? x.lokal : x.info();
            b.append("- ").append(x.id).append(' ').append(i.version()).append(": ")
                    .append(zustand(x).replaceAll("§.", "")).append('\n');
            if (x.hatFehler()) {
                b.append(x.fehler).append('\n').append(x.fehlerLang);
            }
        }
        return b.toString();
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(vorher);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
